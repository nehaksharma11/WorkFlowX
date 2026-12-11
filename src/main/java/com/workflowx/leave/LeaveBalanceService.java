package com.workflowx.leave;

import com.workflowx.auth.RoleName;
import com.workflowx.auth.UserAccount;
import com.workflowx.auth.UserAccountRepository;
import com.workflowx.common.exception.BusinessRuleException;
import com.workflowx.common.exception.ResourceNotFoundException;
import com.workflowx.employee.Employee;
import com.workflowx.employee.EmployeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LeaveBalanceService {
    private final LeaveBalanceRepository balances;
    private final EmployeeRepository employees;
    private final UserAccountRepository users;

    public LeaveBalanceService(LeaveBalanceRepository balances,
                               EmployeeRepository employees,
                               UserAccountRepository users) {
        this.balances = balances;
        this.employees = employees;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<LeaveBalanceResponse> findMine(String email, int year) {
        Employee employee = getUserEmployee(email);
        return balances.findAllByEmployeeIdAndYearOrderByLeaveType(employee.getId(), year)
                .stream().map(LeaveBalanceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<LeaveBalanceResponse> findForEmployee(String email, Long employeeId, int year) {
        requireAdmin(email);
        if (!employees.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found: " + employeeId);
        }
        return balances.findAllByEmployeeIdAndYearOrderByLeaveType(employeeId, year)
                .stream().map(LeaveBalanceResponse::from).toList();
    }

    @Transactional
    public LeaveBalanceResponse setAllocation(String email, Long employeeId, LeaveType type,
                                              int year, int allocatedDays) {
        requireAdmin(email);
        Employee employee = employees.findByIdForLeaveUpdate(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + employeeId));
        LeaveBalance balance = balances.findForUpdate(employeeId, type, year)
                .orElseGet(() -> new LeaveBalance(employee, type, year, allocatedDays));
        if (balance.getId() != null) {
            try {
                balance.allocate(allocatedDays);
            } catch (IllegalArgumentException ex) {
                throw new BusinessRuleException(ex.getMessage());
            }
        }
        return LeaveBalanceResponse.from(balances.save(balance));
    }

    private Employee getUserEmployee(String email) {
        UserAccount user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        if (user.getEmployee() == null) {
            throw new BusinessRuleException("This account is not linked to an employee profile");
        }
        return user.getEmployee();
    }

    private void requireAdmin(String email) {
        UserAccount user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        boolean admin = user.getRoles().stream()
                .anyMatch(role -> role.getName() == RoleName.ADMIN);
        if (!admin) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only administrators can manage leave balances");
        }
    }
}
