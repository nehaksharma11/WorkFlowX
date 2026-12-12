package com.workflowx.department;

import com.workflowx.dashboard.DepartmentSummaryResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<Department, Long> {
    boolean existsByNameIgnoreCase(String name);
    Optional<Department> findByNameIgnoreCase(String name);

    @Query("""
            select new com.workflowx.dashboard.DepartmentSummaryResponse(
                department.id,
                department.name,
                (select count(employee) from Employee employee
                    where employee.department.id = department.id),
                (select count(employee) from Employee employee
                    where employee.department.id = department.id
                      and employee.status = com.workflowx.employee.EmployeeStatus.ACTIVE),
                (select count(task) from Task task
                    where task.assignee.department.id = department.id),
                (select count(task) from Task task
                    where task.assignee.department.id = department.id
                      and task.status = com.workflowx.task.TaskStatus.COMPLETED),
                (select count(request) from LeaveRequest request
                    where request.employee.department.id = department.id
                      and request.status = com.workflowx.leave.LeaveStatus.PENDING)
            )
            from Department department
            where (:departmentId is null or department.id = :departmentId)
            order by department.name
            """)
    java.util.List<DepartmentSummaryResponse> findDepartmentSummaries(
            @Param("departmentId") Long departmentId);
}
