package com.workflowx.employee;

import com.workflowx.department.DepartmentRequest;
import com.workflowx.department.DepartmentService;
import com.workflowx.department.DepartmentResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@DirtiesContext
class EmployeeServiceTest {
    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private EmployeeService employeeService;

    @Test
    void createsEmployeeInDepartment() {
        DepartmentResponse department =
                departmentService.create(new DepartmentRequest("Finance"));

        EmployeeResponse employee = employeeService.create(new EmployeeRequest(
                "EMP-100",
                "Rahul",
                "Sharma",
                "rahul@example.com",
                EmployeeStatus.ACTIVE,
                department.id(),
                null
        ));

        assertThat(employee.id()).isNotNull();
        assertThat(employee.department().name()).isEqualTo("Finance");
    }

    @Test
    void allowsEmployeeUpdateWithoutChangingIdentity() {
        DepartmentResponse department =
                departmentService.create(new DepartmentRequest("Operations"));
        EmployeeResponse employee = employeeService.create(new EmployeeRequest(
                "EMP-200",
                "Alex",
                "Khan",
                "alex@example.com",
                EmployeeStatus.ACTIVE,
                department.id(),
                null
        ));

        EmployeeResponse updated = employeeService.update(employee.id(), new EmployeeRequest(
                "EMP-200",
                "Alexander",
                "Khan",
                "alex@example.com",
                EmployeeStatus.ACTIVE,
                department.id(),
                null
        ));

        assertThat(updated.firstName()).isEqualTo("Alexander");
    }
}
