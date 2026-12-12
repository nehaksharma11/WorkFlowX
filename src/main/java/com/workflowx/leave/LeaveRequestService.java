package com.workflowx.leave;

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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class LeaveRequestService {
    private static final List<LeaveStatus> ACTIVE_STATUSES =
            List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveRequestRepository requests;
    private final LeaveBalanceRepository balances;
    private final ApprovalHistoryRepository approvalHistory;
    private final EmployeeRepository employees;
    private final UserAccountRepository users;
    private final NotificationService notifications;
    private final AuditLogService auditLogs;

    public LeaveRequestService(LeaveRequestRepository requests,
                               LeaveBalanceRepository balances,
                               ApprovalHistoryRepository approvalHistory,
                               EmployeeRepository employees,
                               UserAccountRepository users,
                               NotificationService notifications,
                               AuditLogService auditLogs) {
        this.requests = requests;
        this.balances = balances;
        this.approvalHistory = approvalHistory;
        this.employees = employees;
        this.users = users;
        this.notifications = notifications;
        this.auditLogs = auditLogs;
    }

    @Transactional
    public LeaveRequestResponse submit(String email, LeaveRequestRequest request) {
        if (request.startDate().isAfter(request.endDate())
                || ChronoUnit.DAYS.between(request.startDate(), request.endDate()) >= 366) {
            throw new BusinessRuleException(
                    "Leave request must be a valid range of no more than 366 calendar days");
        }
        UserAccount submitter = getUser(email);
        Employee employee = getEmployeeProfile(submitter);
        if (employee.getStatus() != EmployeeStatus.ACTIVE) {
            throw new BusinessRuleException("Inactive employees cannot submit leave requests");
        }

        Employee lockedEmployee = employees.findByIdForLeaveUpdate(employee.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found: " + employee.getId()));
        Employee approver = lockedEmployee.getManager();
        if (approver == null) {
            throw new BusinessRuleException("No reporting manager is assigned to this employee");
        }
        validateApprover(approver);

        boolean overlaps = requests
                .existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        employee.getId(), ACTIVE_STATUSES, request.endDate(), request.startDate());
        if (overlaps) {
            throw new BusinessRuleException(
                    "Leave request overlaps an existing pending or approved request");
        }
        Map<Integer, Integer> requestedDays = daysByYear(request.startDate(), request.endDate());
        for (Map.Entry<Integer, Integer> yearDays : requestedDays.entrySet()) {
            LeaveBalance balance = balances
                    .findByEmployeeIdAndLeaveTypeAndYear(employee.getId(), request.leaveType(),
                            yearDays.getKey())
                    .orElseThrow(() -> new BusinessRuleException(
                            "No " + request.leaveType() + " leave balance is configured for "
                                    + yearDays.getKey()));
            if (balance.availableDays() < yearDays.getValue()) {
                throw new BusinessRuleException(
                        "Insufficient " + request.leaveType() + " leave balance for "
                                + yearDays.getKey());
            }
        }

        LeaveRequest leaveRequest = requests.save(new LeaveRequest(
                lockedEmployee, approver, request.leaveType(), request.startDate(),
                request.endDate(), request.reason().trim()));
        UserAccount approverAccount = users.findByEmployee_Id(approver.getId())
                .orElseThrow(() -> new BusinessRuleException(
                        "Reporting manager has no registered user account"));
        notifications.notifyUser(approverAccount, "Leave request pending",
                lockedEmployee.getFirstName() + " " + lockedEmployee.getLastName()
                        + " submitted a " + request.leaveType() + " leave request",
                "LEAVE_REQUEST", leaveRequest.getId());
        auditLogs.record(submitter, "LEAVE_REQUEST_SUBMITTED", "LEAVE_REQUEST",
                leaveRequest.getId(), "type=" + request.leaveType()
                        + ";startDate=" + request.startDate() + ";endDate=" + request.endDate());
        return LeaveRequestResponse.from(leaveRequest);
    }

    @Transactional(readOnly = true)
    public Page<LeaveRequestResponse> findMine(String email, Pageable pageable) {
        Employee employee = getEmployeeProfile(getUser(email));
        return requests.findAllByEmployeeIdOrderByCreatedAtDesc(employee.getId(), pageable)
                .map(LeaveRequestResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<LeaveRequestResponse> findPending(String email, Pageable pageable) {
        UserAccount user = getUser(email);
        if (hasRole(user, RoleName.ADMIN)) {
            return requests.findAllByStatusOrderByCreatedAtAsc(LeaveStatus.PENDING, pageable)
                    .map(LeaveRequestResponse::from);
        }
        if (!hasRole(user, RoleName.MANAGER) || user.getEmployee() == null) {
            throw new AccessDeniedException("Only assigned managers can view pending leave requests");
        }
        if (!user.isEnabled() || user.getEmployee().getStatus() != EmployeeStatus.ACTIVE) {
            throw new AccessDeniedException("Inactive managers cannot view pending leave requests");
        }
        return requests.findAllByApproverIdAndStatusOrderByCreatedAtAsc(
                        user.getEmployee().getId(), LeaveStatus.PENDING, pageable)
                .map(LeaveRequestResponse::from);
    }

    @Transactional(readOnly = true)
    public LeaveRequestResponse findById(String email, Long requestId) {
        UserAccount user = getUser(email);
        LeaveRequest request = getRequest(requestId);
        assertCanView(user, request);
        return LeaveRequestResponse.from(request);
    }

    @Transactional
    public LeaveRequestResponse approve(String email, Long requestId, String comment) {
        return decide(email, requestId, LeaveStatus.APPROVED, comment);
    }

    @Transactional
    public LeaveRequestResponse reject(String email, Long requestId, String comment) {
        return decide(email, requestId, LeaveStatus.REJECTED, comment);
    }

    @Transactional(readOnly = true)
    public List<ApprovalHistoryResponse> findHistory(String email, Long requestId) {
        UserAccount user = getUser(email);
        LeaveRequest request = getRequest(requestId);
        assertCanView(user, request);
        return approvalHistory.findAllByLeaveRequestIdOrderByCreatedAtAsc(requestId).stream()
                .map(ApprovalHistoryResponse::from)
                .toList();
    }

    private LeaveRequestResponse decide(String email, Long requestId, LeaveStatus decision,
                                        String comment) {
        UserAccount actor = getUser(email);
        LeaveRequest request = requests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Leave request not found: " + requestId));
        assertCanApprove(actor, request);
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new BusinessRuleException("Only pending leave requests can be decided");
        }

        if (decision == LeaveStatus.APPROVED) {
            deductBalances(request);
        }
        request.setStatus(decision);
        approvalHistory.save(new ApprovalHistory(request, actor, decision,
                comment == null ? null : comment.trim()));
        notifications.notifyEmployee(request.getEmployee(),
                decision == LeaveStatus.APPROVED ? "Leave request approved" : "Leave request rejected",
                "Your " + request.getLeaveType() + " leave request was "
                        + decision.name().toLowerCase(),
                "LEAVE_REQUEST", request.getId());
        auditLogs.record(actor,
                decision == LeaveStatus.APPROVED ? "LEAVE_REQUEST_APPROVED" : "LEAVE_REQUEST_REJECTED",
                "LEAVE_REQUEST", request.getId(),
                "type=" + request.getLeaveType() + ";from=" + request.getStartDate()
                        + ";to=" + request.getEndDate());
        return LeaveRequestResponse.from(request);
    }

    private void deductBalances(LeaveRequest request) {
        Map<Integer, Integer> daysByYear = daysByYear(request.getStartDate(), request.getEndDate());
        List<LeaveBalance> balancesToSave = new ArrayList<>();
        List<Map.Entry<Integer, Integer>> yearlyDays = new ArrayList<>(daysByYear.entrySet());
        for (Map.Entry<Integer, Integer> yearDays : yearlyDays) {
            LeaveBalance balance = balances.findForUpdate(
                            request.getEmployee().getId(), request.getLeaveType(), yearDays.getKey())
                    .orElseThrow(() -> new BusinessRuleException(
                            "No " + request.getLeaveType() + " leave balance is configured for "
                                    + yearDays.getKey()));
            if (balance.availableDays() < yearDays.getValue()) {
                throw new BusinessRuleException(
                        "Insufficient " + request.getLeaveType() + " leave balance for "
                                + yearDays.getKey());
            }
            balancesToSave.add(balance);
        }
        for (int i = 0; i < balancesToSave.size(); i++) {
            try {
                balancesToSave.get(i).deduct(yearlyDays.get(i).getValue());
            } catch (IllegalArgumentException ex) {
                throw new BusinessRuleException(ex.getMessage());
            }
        }
        balances.saveAll(balancesToSave);
    }

    private Map<Integer, Integer> daysByYear(LocalDate startDate, LocalDate endDate) {
        Map<Integer, Integer> result = new TreeMap<>();
        LocalDate segmentStart = startDate;
        while (!segmentStart.isAfter(endDate)) {
            int year = segmentStart.getYear();
            LocalDate endOfYear = LocalDate.of(year, 12, 31);
            LocalDate currentEnd = endDate.isBefore(endOfYear) ? endDate : endOfYear;
            result.put(year, Math.toIntExact(ChronoUnit.DAYS.between(segmentStart, currentEnd) + 1));
            if (currentEnd.equals(endDate)) {
                break;
            }
            segmentStart = currentEnd.plusDays(1);
        }
        return result;
    }

    private void validateApprover(Employee approver) {
        if (approver.getStatus() != EmployeeStatus.ACTIVE) {
            throw new BusinessRuleException("Reporting manager is inactive");
        }
        UserAccount account = users.findByEmployee_Id(approver.getId())
                .orElseThrow(() -> new BusinessRuleException(
                        "Reporting manager has no registered user account"));
        if (!account.isEnabled() || !hasRole(account, RoleName.MANAGER)) {
            throw new BusinessRuleException("Reporting manager is not authorized to approve leave");
        }
    }

    private void assertCanApprove(UserAccount actor, LeaveRequest request) {
        if (actor.getEmployee() != null
                && actor.getEmployee().getId().equals(request.getEmployee().getId())) {
            throw new AccessDeniedException("Employees cannot approve their own leave requests");
        }
        if (hasRole(actor, RoleName.ADMIN)) {
            return;
        }
        if (!hasRole(actor, RoleName.MANAGER) || actor.getEmployee() == null
                || !actor.getEmployee().getId().equals(request.getApprover().getId())) {
            throw new AccessDeniedException("Only the assigned manager can decide this request");
        }
        if (!actor.isEnabled() || actor.getEmployee().getStatus() != EmployeeStatus.ACTIVE) {
            throw new AccessDeniedException("Inactive managers cannot decide leave requests");
        }
    }

    private void assertCanView(UserAccount user, LeaveRequest request) {
        if (hasRole(user, RoleName.ADMIN)
                || (user.getEmployee() != null
                && (user.getEmployee().getId().equals(request.getEmployee().getId())
                || user.getEmployee().getId().equals(request.getApprover().getId())))) {
            return;
        }
        throw new AccessDeniedException("You are not authorized to view this leave request");
    }

    private Employee getEmployeeProfile(UserAccount user) {
        if (user.getEmployee() == null) {
            throw new BusinessRuleException("This account is not linked to an employee profile");
        }
        return user.getEmployee();
    }

    private UserAccount getUser(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private LeaveRequest getRequest(Long id) {
        return requests.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found: " + id));
    }

    private boolean hasRole(UserAccount user, RoleName roleName) {
        return user.getRoles().stream().anyMatch(role -> role.getName() == roleName);
    }
}
