package com.workflowx.leave;

import jakarta.validation.constraints.Size;

public record LeaveDecisionRequest(@Size(max = 2000) String comment) {}
