package com.workflowx.employee;

import com.workflowx.department.DepartmentResponse;

public record EmployeeResponse(
        Long id,
        String employeeNumber,
        String firstName,
        String lastName,
        String email,
        EmployeeStatus status,
        DepartmentResponse department,
        Long managerId,
        String managerName
) {
    public static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getEmployeeNumber(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getStatus(),
                DepartmentResponse.from(employee.getDepartment()),
                employee.getManager() == null ? null : employee.getManager().getId(),
                employee.getManager() == null ? null : employee.getManager().getFirstName()
                        + " " + employee.getManager().getLastName()
        );
    }
}
