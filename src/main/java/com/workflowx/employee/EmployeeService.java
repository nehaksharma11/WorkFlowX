package com.workflowx.employee;

import com.workflowx.common.exception.DuplicateResourceException;
import com.workflowx.common.exception.ResourceNotFoundException;
import com.workflowx.department.Department;
import com.workflowx.department.DepartmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeService {
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;

    public EmployeeService(EmployeeRepository employees,
                           DepartmentRepository departments) {
        this.employees = employees;
        this.departments = departments;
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
        Employee employee = new Employee(
                request.employeeNumber().trim(),
                request.firstName().trim(),
                request.lastName().trim(),
                request.email().trim().toLowerCase(),
                request.status(),
                department
        );
        return EmployeeResponse.from(employees.save(employee));
    }

    @Transactional
    public EmployeeResponse update(Long id, EmployeeRequest request) {
        Employee employee = getEmployee(id);
        validateUniqueFields(request.employeeNumber(), request.email(), id);
        Department department = getDepartment(request.departmentId());
        employee.setEmployeeNumber(request.employeeNumber().trim());
        employee.setFirstName(request.firstName().trim());
        employee.setLastName(request.lastName().trim());
        employee.setEmail(request.email().trim().toLowerCase());
        employee.setStatus(request.status());
        employee.setDepartment(department);
        return EmployeeResponse.from(employees.save(employee));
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
}
