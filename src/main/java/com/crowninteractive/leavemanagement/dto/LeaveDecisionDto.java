package com.crowninteractive.leavemanagement.dto;

import com.crowninteractive.leavemanagement.entity.LeaveStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LeaveDecisionDto(

        @NotNull(message = "Decision is required")
        LeaveStatus decision,

        @Size(max = 500, message = "Comment cannot exceed 500 characters")
        String managerComment

) {}