package com.workflowx.task;

import com.workflowx.auth.RoleName;
import com.workflowx.auth.UserAccount;
import com.workflowx.auth.UserAccountRepository;
import com.workflowx.audit.AuditLogService;
import com.workflowx.common.exception.BusinessRuleException;
import com.workflowx.common.exception.ResourceNotFoundException;
import com.workflowx.employee.Employee;
import com.workflowx.employee.EmployeeRepository;
import com.workflowx.employee.EmployeeStatus;
import com.workflowx.notification.NotificationService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class TaskService {
    private final TaskRepository tasks;
    private final TaskCommentRepository comments;
    private final TaskHistoryRepository history;
    private final UserAccountRepository users;
    private final EmployeeRepository employees;
    private final NotificationService notifications;
    private final AuditLogService auditLogs;

    public TaskService(TaskRepository tasks,
                       TaskCommentRepository comments,
                       TaskHistoryRepository history,
                       UserAccountRepository users,
                       EmployeeRepository employees,
                       NotificationService notifications,
                       AuditLogService auditLogs) {
        this.tasks = tasks;
        this.comments = comments;
        this.history = history;
        this.users = users;
        this.employees = employees;
        this.notifications = notifications;
        this.auditLogs = auditLogs;
    }

    @Transactional
    public TaskResponse create(String email, TaskRequest request) {
        UserAccount creator = getUser(email);
        if (!hasRole(creator, RoleName.ADMIN) && !hasRole(creator, RoleName.MANAGER)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only administrators and managers can create tasks");
        }

        Employee assignee = employees.findById(request.assigneeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found: " + request.assigneeId()));
        if (assignee.getStatus() != EmployeeStatus.ACTIVE) {
            throw new BusinessRuleException("Tasks can only be assigned to active employees");
        }

        Task task = tasks.save(new Task(
                request.title().trim(),
                request.description() == null ? null : request.description().trim(),
                request.priority(),
                request.dueDate(),
                creator,
                assignee
        ));
        history.save(new TaskHistory(task, creator, null, TaskStatus.TODO));
        notifications.notifyEmployee(assignee, "Task assigned",
                "A new task has been assigned to you: " + task.getTitle(),
                "TASK", task.getId());
        auditLogs.record(creator, "TASK_CREATED", "TASK", task.getId(),
                "priority=" + task.getPriority() + ";assigneeId=" + assignee.getId());
        return TaskResponse.from(task);
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> findAll(String email, TaskStatus status, TaskPriority priority,
                                      Long assigneeId, LocalDate dueBefore, String query,
                                      Pageable pageable) {
        UserAccount user = getUser(email);
        Specification<Task> specification = (root, criteriaQuery, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!hasRole(user, RoleName.ADMIN)) {
                Predicate createdByUser = builder.equal(root.get("creator").get("id"), user.getId());
                if (user.getEmployee() == null) {
                    predicates.add(createdByUser);
                } else {
                    Predicate assignedToUser = builder.equal(
                            root.get("assignee").get("id"), user.getEmployee().getId());
                    predicates.add(builder.or(createdByUser, assignedToUser));
                }
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(builder.equal(root.get("priority"), priority));
            }
            if (assigneeId != null) {
                predicates.add(builder.equal(root.get("assignee").get("id"), assigneeId));
            }
            if (dueBefore != null) {
                predicates.add(builder.lessThanOrEqualTo(root.get("dueDate"), dueBefore));
            }
            if (query != null && !query.isBlank()) {
                predicates.add(builder.like(builder.lower(root.get("title")),
                        "%" + query.trim().toLowerCase() + "%"));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        return tasks.findAll(specification, pageable).map(TaskResponse::from);
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(String email, Long taskId) {
        UserAccount user = getUser(email);
        Task task = getTask(taskId);
        assertCanAccess(user, task);
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse updateStatus(String email, Long taskId, TaskStatus requestedStatus) {
        UserAccount actor = getUser(email);
        Task task = tasks.findByIdForUpdate(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));
        assertCanAccess(actor, task);
        TaskStatus currentStatus = task.getStatus();
        if (currentStatus == requestedStatus) {
            return TaskResponse.from(task);
        }
        if (!isAllowedTransition(currentStatus, requestedStatus)) {
            throw new BusinessRuleException(
                    "Task cannot transition from " + currentStatus + " to " + requestedStatus);
        }
        task.setStatus(requestedStatus);
        history.save(new TaskHistory(task, actor, currentStatus, requestedStatus));
        notifyOtherTaskParticipant(task, actor, "Task status updated",
                "Task \"" + task.getTitle() + "\" is now " + requestedStatus);
        auditLogs.record(actor, "TASK_STATUS_CHANGED", "TASK", task.getId(),
                "from=" + currentStatus + ";to=" + requestedStatus);
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskCommentResponse addComment(String email, Long taskId, TaskCommentRequest request) {
        UserAccount author = getUser(email);
        Task task = getTask(taskId);
        assertCanAccess(author, task);
        TaskComment comment = comments.save(
                new TaskComment(task, author, request.content().trim()));
        notifyOtherTaskParticipant(task, author, "New task comment",
                "A comment was added to task \"" + task.getTitle() + "\"");
        auditLogs.record(author, "TASK_COMMENT_ADDED", "TASK", task.getId(),
                "commentId=" + comment.getId());
        return TaskCommentResponse.from(comment, taskId);
    }

    @Transactional(readOnly = true)
    public List<TaskCommentResponse> findComments(String email, Long taskId) {
        UserAccount user = getUser(email);
        Task task = getTask(taskId);
        assertCanAccess(user, task);
        return comments.findAllByTaskIdOrderByCreatedAtAsc(taskId).stream()
                .map(comment -> TaskCommentResponse.from(comment, taskId))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TaskHistoryResponse> findHistory(String email, Long taskId) {
        UserAccount user = getUser(email);
        Task task = getTask(taskId);
        assertCanAccess(user, task);
        return history.findAllByTaskIdOrderByChangedAtAsc(taskId).stream()
                .map(TaskHistoryResponse::from)
                .toList();
    }

    private UserAccount getUser(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private Task getTask(Long id) {
        return tasks.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + id));
    }

    private void assertCanAccess(UserAccount user, Task task) {
        if (hasRole(user, RoleName.ADMIN)
                || task.getCreator().getId().equals(user.getId())
                || (user.getEmployee() != null
                && task.getAssignee().getId().equals(user.getEmployee().getId()))) {
            return;
        }
        throw new org.springframework.security.access.AccessDeniedException(
                "You are not authorized to access this task");
    }

    private boolean hasRole(UserAccount user, RoleName roleName) {
        return user.getRoles().stream().anyMatch(role -> role.getName() == roleName);
    }

    private void notifyOtherTaskParticipant(Task task, UserAccount actor,
                                            String title, String message) {
        if (!task.getCreator().getId().equals(actor.getId())) {
            notifications.notifyUser(task.getCreator(), title, message, "TASK", task.getId());
        }
        if (task.getAssignee().getId() != null) {
            users.findByEmployee_Id(task.getAssignee().getId()).ifPresent(assignee -> {
                if (!assignee.getId().equals(actor.getId())
                        && !assignee.getId().equals(task.getCreator().getId())) {
                    notifications.notifyUser(assignee, title, message, "TASK", task.getId());
                }
            });
        }
    }

    private boolean isAllowedTransition(TaskStatus current, TaskStatus requested) {
        return switch (current) {
            case TODO -> Set.of(TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED, TaskStatus.COMPLETED)
                    .contains(requested);
            case IN_PROGRESS -> Set.of(TaskStatus.TODO, TaskStatus.BLOCKED, TaskStatus.COMPLETED)
                    .contains(requested);
            case BLOCKED -> Set.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS).contains(requested);
            case COMPLETED -> false;
        };
    }
}
