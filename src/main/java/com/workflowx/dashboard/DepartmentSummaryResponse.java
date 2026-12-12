package com.workflowx.dashboard;

public record DepartmentSummaryResponse(
        Long departmentId,
        String departmentName,
        long employeeCount,
        long activeEmployeeCount,
        long taskCount,
        long completedTaskCount,
        long pendingLeaveRequestCount
) {}
