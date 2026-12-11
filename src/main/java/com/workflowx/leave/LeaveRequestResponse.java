package com.workflowx.leave;

import java.time.Instant;
import java.time.LocalDate;

public record LeaveRequestResponse(
        Long id,
        Long employeeId,
        String employeeName,
        Long approverId,
        String approverName,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        int requestedDays,
        String reason,
        LeaveStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static LeaveRequestResponse from(LeaveRequest request) {
        return new LeaveRequestResponse(
                request.getId(),
                request.getEmployee().getId(),
                request.getEmployee().getFirstName() + " " + request.getEmployee().getLastName(),
                request.getApprover().getId(),
                request.getApprover().getFirstName() + " " + request.getApprover().getLastName(),
                request.getLeaveType(),
                request.getStartDate(),
                request.getEndDate(),
                (int) (request.getEndDate().toEpochDay() - request.getStartDate().toEpochDay() + 1),
                request.getReason(),
                request.getStatus(),
                request.getCreatedAt(),
                request.getUpdatedAt()
        );
    }
}
