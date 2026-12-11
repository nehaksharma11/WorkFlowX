package com.workflowx.leave;

public record LeaveBalanceResponse(
        Long employeeId,
        LeaveType leaveType,
        int year,
        int allocatedDays,
        int usedDays,
        int availableDays
) {
    public static LeaveBalanceResponse from(LeaveBalance balance) {
        return new LeaveBalanceResponse(
                balance.getEmployee().getId(),
                balance.getLeaveType(),
                balance.getYear(),
                balance.getAllocatedDays(),
                balance.getUsedDays(),
                balance.availableDays()
        );
    }
}
