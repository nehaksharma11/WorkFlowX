package com.workflowx.leave;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record LeaveBalanceRequest(
        @NotNull @Min(0) @Max(366) Integer allocatedDays
) {}
