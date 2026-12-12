package com.workflowx.dashboard;

public record DashboardSummaryResponse(
        long totalEmployees,
        long activeEmployees,
        long totalTasks,
        long todoTasks,
        long inProgressTasks,
        long blockedTasks,
        long completedTasks,
        long overdueTasks,
        long pendingLeaveRequests,
        long approvedLeaveRequests,
        long rejectedLeaveRequests,
        long pendingApprovals
) {}
