package com.workflowx.employee;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    boolean existsByEmployeeNumberIgnoreCase(String employeeNumber);
    boolean existsByEmailIgnoreCase(String email);
    Optional<Employee> findByEmployeeNumberIgnoreCase(String employeeNumber);
    Optional<Employee> findByEmailIgnoreCase(String email);
}
