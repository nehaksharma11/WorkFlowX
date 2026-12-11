package com.workflowx.employee;

import com.workflowx.auth.RoleName;
import jakarta.validation.constraints.NotNull;

public record RoleAssignmentRequest(@NotNull RoleName role) {}
