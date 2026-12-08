package com.crowninteractive.leavemanagement.dto;

import com.crowninteractive.leavemanagement.entity.LeaveStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record LeaveResponseDto(

        Long id,

        Long employeeId,

        String employeeName,

        LocalDate startDate,

        LocalDate endDate,

        Integer totalDays,

        String reason,

        LeaveStatus status,

        String decisionComment,

        LocalDateTime createdAt,

        LocalDateTime decidedAt

) {}