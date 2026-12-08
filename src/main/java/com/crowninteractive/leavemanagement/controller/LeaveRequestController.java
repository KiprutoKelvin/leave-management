package com.crowninteractive.leavemanagement.controller;

import com.crowninteractive.leavemanagement.dto.*;
import com.crowninteractive.leavemanagement.service.LeaveRequestService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/leave-requests")
@Validated
@Tag(name = "Leave Management", description = "Employee leave request APIs")
public class LeaveRequestController {

    private final LeaveRequestService leaveRequestService;

    public LeaveRequestController(
            LeaveRequestService leaveRequestService) {
        this.leaveRequestService = leaveRequestService;
    }

    // ==========================================
    // CREATE LEAVE REQUEST
    // ==========================================

    @PostMapping
    @Operation(summary = "Create a new leave request")
    public ResponseEntity<LeaveResponseDto> createLeaveRequest(
            @Valid @RequestBody CreateLeaveRequestDto request) {

        LeaveResponseDto response =
                leaveRequestService.createLeaveRequest(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // ==========================================
    // GET LEAVE REQUEST BY ID
    // ==========================================

    @GetMapping("/{id}")
    @Operation(summary = "Retrieve leave request by ID")
    public ResponseEntity<LeaveResponseDto> getLeaveRequest(
            @PathVariable @Positive Long id) {

        return ResponseEntity.ok(
                leaveRequestService.getLeaveRequest(id)
        );
    }

    // ==========================================
    // APPROVE OR REJECT LEAVE REQUEST
    // ==========================================

    @PatchMapping("/{id}/decision")
    @Operation(summary = "Approve or reject a leave request")
    public ResponseEntity<LeaveResponseDto> decideLeaveRequest(
            @PathVariable @Positive Long id,
            @Valid @RequestBody LeaveDecisionDto decisionDto) {

        return ResponseEntity.ok(
                leaveRequestService.decideLeaveRequest(
                        id,
                        decisionDto
                )
        );
    }

    // ==========================================
    // LIST EMPLOYEE REQUESTS WITH PAGINATION
    // ==========================================

    @GetMapping
    @Operation(summary = "List employee leave requests with pagination")
    public ResponseEntity<PageResponseDto<LeaveResponseDto>>
    getEmployeeLeaveRequests(

            @RequestParam @Positive Long employeeId,

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page must be >= 0 and size must be between 1 and 100"
            );
        }

        Pageable pageable = PageRequest.of(page, size);

        return ResponseEntity.ok(
                leaveRequestService.getEmployeeLeaveRequests(
                        employeeId,
                        pageable
                )
        );
    }
}