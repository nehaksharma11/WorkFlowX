package com.workflowx.employee;

import com.workflowx.common.exception.DuplicateResourceException;
import com.workflowx.common.exception.ResourceNotFoundException;
import com.workflowx.auth.Role;
import com.workflowx.auth.RoleName;
import com.workflowx.auth.RoleRepository;
import com.workflowx.auth.UserAccount;
import com.workflowx.auth.UserAccountRepository;
import com.workflowx.department.Department;
import com.workflowx.department.DepartmentRepository;
import com.workflowx.common.exception.BusinessRuleException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeService {
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final UserAccountRepository users;
    private final RoleRepository roles;

    public EmployeeService(EmployeeRepository employees,
                           DepartmentRepository departments,
                           UserAccountRepository users,
                           RoleRepository roles) {
        this.employees = employees;
        this.departments = departments;
        this.users = users;
        this.roles = roles;
    }

    @Transactional(readOnly = true)
    public Page<EmployeeResponse> findAll(Pageable pageable) {
        return employees.findAll(pageable).map(EmployeeResponse::from);
    }

    @Transactional(readOnly = true)
    public EmployeeResponse findById(Long id) {
        return EmployeeResponse.from(getEmployee(id));
    }

    @Transactional
    public EmployeeResponse create(EmployeeRequest request) {
        validateUniqueFields(request.employeeNumber(), request.email(), null);
        Department department = getDepartment(request.departmentId());
        Employee manager = getManager(request.managerId(), null);
        Employee employee = new Employee(
                request.employeeNumber().trim(),
                request.firstName().trim(),
                request.lastName().trim(),
                request.email().trim().toLowerCase(),
                request.status(),
                department,
                manager
        );
        return EmployeeResponse.from(employees.save(employee));
    }

    @Transactional
    public EmployeeResponse update(Long id, EmployeeRequest request) {
        Employee employee = getEmployee(id);
        validateUniqueFields(request.employeeNumber(), request.email(), id);
        Department department = getDepartment(request.departmentId());
        Employee manager = getManager(request.managerId(), id);
        employee.setEmployeeNumber(request.employeeNumber().trim());
        employee.setFirstName(request.firstName().trim());
        employee.setLastName(request.lastName().trim());
        employee.setEmail(request.email().trim().toLowerCase());
        employee.setStatus(request.status());
        employee.setDepartment(department);
        employee.setManager(manager);
        return EmployeeResponse.from(employees.save(employee));
    }

    @Transactional
    public void assignRole(Long employeeId, RoleName roleName) {
        getEmployee(employeeId);
        UserAccount account = users.findByEmployee_Id(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee does not have a registered user account"));
        Role role = roles.findByName(roleName)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleName));
        account.addRole(role);
    }

    @Transactional
    public void removeRole(Long employeeId, RoleName roleName) {
        getEmployee(employeeId);
        UserAccount account = users.findByEmployee_Id(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee does not have a registered user account"));
        Role role = roles.findByName(roleName)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleName));
        if (!account.getRoles().contains(role)) {
            return;
        }
        if (account.getRoles().size() == 1) {
            throw new BusinessRuleException("An account must retain at least one role");
        }
        if (roleName == RoleName.ADMIN && users.countByRoles_Name(RoleName.ADMIN) <= 1) {
            throw new BusinessRuleException("Cannot remove the last administrator role");
        }
        if (roleName == RoleName.MANAGER && employees.existsByManagerId(employeeId)) {
            throw new BusinessRuleException(
                    "Cannot remove manager role while employees report to this employee");
        }
        account.removeRole(role);
    }

    @Transactional
    public void delete(Long id) {
        employees.delete(getEmployee(id));
    }

    private void validateUniqueFields(String employeeNumber, String email, Long employeeId) {
        if (employees.existsByEmployeeNumberIgnoreCase(employeeNumber)) {
            if (employeeId == null
                    || employees.findByEmployeeNumberIgnoreCase(employeeNumber)
                    .map(Employee::getId).filter(id -> id.equals(employeeId)).isEmpty()) {
                throw new DuplicateResourceException("Employee number already exists");
            }
        }
        if (employees.existsByEmailIgnoreCase(email)) {
            if (employeeId == null
                    || employees.findByEmailIgnoreCase(email)
                    .map(Employee::getId).filter(id -> id.equals(employeeId)).isEmpty()) {
                throw new DuplicateResourceException("Employee email already exists");
            }
        }
    }

    private Employee getEmployee(Long id) {
        return employees.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
    }

    private Department getDepartment(Long id) {
        return departments.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + id));
    }

    private Employee getManager(Long managerId, Long employeeId) {
        if (managerId == null) {
            return null;
        }
        Employee manager = getEmployee(managerId);
        if (managerId.equals(employeeId)) {
            throw new BusinessRuleException("An employee cannot be their own manager");
        }
        if (manager.getStatus() != EmployeeStatus.ACTIVE) {
            throw new BusinessRuleException("Reporting manager must be active");
        }
        UserAccount managerAccount = users.findByEmployee_Id(managerId)
                .orElseThrow(() -> new BusinessRuleException(
                        "Reporting manager must have an active user account"));
        boolean hasManagerRole = managerAccount.getRoles().stream()
                .anyMatch(role -> role.getName() == RoleName.MANAGER);
        if (!hasManagerRole || !managerAccount.isEnabled()) {
            throw new BusinessRuleException("Reporting manager must have the MANAGER role");
        }

        Employee ancestor = manager;
        while (ancestor != null) {
            if (ancestor.getId().equals(employeeId)) {
                throw new BusinessRuleException("Reporting relationship would create a cycle");
            }
            ancestor = ancestor.getManager();
        }
        return manager;
    }
}
