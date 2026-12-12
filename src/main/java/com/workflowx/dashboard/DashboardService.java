package com.workflowx.dashboard;

import com.workflowx.auth.RoleName;
import com.workflowx.auth.UserAccount;
import com.workflowx.auth.UserAccountRepository;
import com.workflowx.common.exception.ResourceNotFoundException;
import com.workflowx.department.DepartmentRepository;
import com.workflowx.employee.Employee;
import com.workflowx.employee.EmployeeRepository;
import com.workflowx.employee.EmployeeStatus;
import com.workflowx.leave.LeaveRequestRepository;
import com.workflowx.leave.LeaveStatus;
import com.workflowx.task.TaskRepository;
import com.workflowx.task.TaskStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
@Service
public class DashboardService {
    private final UserAccountRepository users;
    private final EmployeeRepository employees;
    private final TaskRepository tasks;
    private final LeaveRequestRepository leaveRequests;
    private final DepartmentRepository departments;

    public DashboardService(UserAccountRepository users,
                            EmployeeRepository employees,
                            TaskRepository tasks,
                            LeaveRequestRepository leaveRequests,
                            DepartmentRepository departments) {
        this.users = users;
        this.employees = employees;
        this.tasks = tasks;
        this.leaveRequests = leaveRequests;
        this.departments = departments;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse summary(String email) {
        UserAccount user = getUser(email);
        boolean admin = hasRole(user, RoleName.ADMIN);
        Employee employee = user.getEmployee();

        long totalEmployees;
        long activeEmployees;
        long totalTasks;
        long todoTasks;
        long inProgressTasks;
        long blockedTasks;
        long completedTasks;
        long overdueTasks;
        long pendingLeaves;
        long approvedLeaves;
        long rejectedLeaves;
        long pendingApprovals;

        if (admin) {
            totalEmployees = employees.count();
            activeEmployees = employees.countByStatus(EmployeeStatus.ACTIVE);
            totalTasks = tasks.count();
            todoTasks = tasks.countByStatus(TaskStatus.TODO);
            inProgressTasks = tasks.countByStatus(TaskStatus.IN_PROGRESS);
            blockedTasks = tasks.countByStatus(TaskStatus.BLOCKED);
            completedTasks = tasks.countByStatus(TaskStatus.COMPLETED);
            overdueTasks = tasks.countOverdue(LocalDate.now(), TaskStatus.COMPLETED);
            pendingLeaves = leaveRequests.countByStatus(LeaveStatus.PENDING);
            approvedLeaves = leaveRequests.countByStatus(LeaveStatus.APPROVED);
            rejectedLeaves = leaveRequests.countByStatus(LeaveStatus.REJECTED);
            pendingApprovals = pendingLeaves;
        } else {
            if (employee == null) {
                throw new AccessDeniedException("Dashboard requires an employee profile");
            }
            if (hasRole(user, RoleName.MANAGER)) {
                if (!user.isEnabled() || employee.getStatus() != EmployeeStatus.ACTIVE) {
                    throw new AccessDeniedException("Inactive managers cannot view the dashboard");
                }
                totalEmployees = employees.countByDepartmentId(employee.getDepartment().getId());
                activeEmployees = employees.countByDepartmentIdAndStatus(
                        employee.getDepartment().getId(), EmployeeStatus.ACTIVE);
            } else {
                totalEmployees = 1;
                activeEmployees = employee.getStatus() == EmployeeStatus.ACTIVE ? 1 : 0;
            }
            Long employeeId = employee.getId();
            Long userId = user.getId();
            totalTasks = tasks.countVisibleToUser(userId, employeeId, null);
            todoTasks = tasks.countVisibleToUser(userId, employeeId, TaskStatus.TODO);
            inProgressTasks = tasks.countVisibleToUser(userId, employeeId, TaskStatus.IN_PROGRESS);
            blockedTasks = tasks.countVisibleToUser(userId, employeeId, TaskStatus.BLOCKED);
            completedTasks = tasks.countVisibleToUser(userId, employeeId, TaskStatus.COMPLETED);
            overdueTasks = tasks.countOverdueVisibleToUser(userId, employeeId,
                    LocalDate.now(), TaskStatus.COMPLETED);
            pendingLeaves = leaveRequests.countByEmployeeIdAndStatus(
                    employeeId, LeaveStatus.PENDING);
            approvedLeaves = leaveRequests.countByEmployeeIdAndStatus(
                    employeeId, LeaveStatus.APPROVED);
            rejectedLeaves = leaveRequests.countByEmployeeIdAndStatus(
                    employeeId, LeaveStatus.REJECTED);
            pendingApprovals = hasRole(user, RoleName.MANAGER)
                    ? leaveRequests.countByApproverIdAndStatus(employeeId, LeaveStatus.PENDING) : 0;
        }

        return new DashboardSummaryResponse(totalEmployees, activeEmployees, totalTasks,
                todoTasks, inProgressTasks, blockedTasks, completedTasks, overdueTasks,
                pendingLeaves, approvedLeaves, rejectedLeaves, pendingApprovals);
    }

    @Transactional(readOnly = true)
    public List<DepartmentSummaryResponse> departmentSummaries(String email) {
        UserAccount user = getUser(email);
        if (hasRole(user, RoleName.ADMIN)) {
            return departments.findDepartmentSummaries(null);
        }
        Employee employee = user.getEmployee();
        if (!hasRole(user, RoleName.MANAGER) || employee == null) {
            throw new AccessDeniedException("Only administrators and managers can view department summaries");
        }
        if (!user.isEnabled() || employee.getStatus() != EmployeeStatus.ACTIVE) {
            throw new AccessDeniedException("Inactive managers cannot view department summaries");
        }
        return departments.findDepartmentSummaries(employee.getDepartment().getId());
    }

    private UserAccount getUser(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private boolean hasRole(UserAccount user, RoleName roleName) {
        return user.getRoles().stream().anyMatch(role -> role.getName() == roleName);
    }
}
