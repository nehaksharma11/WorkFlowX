package com.workflowx.employee;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    boolean existsByEmployeeNumberIgnoreCase(String employeeNumber);
    boolean existsByEmailIgnoreCase(String email);
    Optional<Employee> findByEmployeeNumberIgnoreCase(String employeeNumber);
    Optional<Employee> findByEmailIgnoreCase(String email);
    boolean existsByManagerId(Long managerId);
    long countByStatus(EmployeeStatus status);
    long countByDepartmentId(Long departmentId);
    long countByDepartmentIdAndStatus(Long departmentId, EmployeeStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select employee from Employee employee where employee.id = :id")
    Optional<Employee> findByIdForLeaveUpdate(@Param("id") Long id);
}
