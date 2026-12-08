package com.crowninteractive.leavemanagement.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record CreateLeaveRequestDto(

        @NotNull(message = "Employee ID is required")
        @Positive(message = "Employee ID must be positive")
        Long employeeId,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate,

        @NotBlank(message = "Reason is required")
        @Size(max = 500, message = "Reason cannot exceed 500 characters")
        String reason

) {}