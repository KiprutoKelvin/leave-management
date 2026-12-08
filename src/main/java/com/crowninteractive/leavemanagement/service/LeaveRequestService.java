package com.crowninteractive.leavemanagement.service;

import com.crowninteractive.leavemanagement.dto.*;
import com.crowninteractive.leavemanagement.entity.*;
import com.crowninteractive.leavemanagement.exception.*;
import com.crowninteractive.leavemanagement.repository.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class LeaveRequestService {

    private static final List<LeaveStatus> ACTIVE_STATUSES =
            List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveCalculationService leaveCalculationService;

    public LeaveRequestService(
            LeaveRequestRepository leaveRequestRepository,
            EmployeeRepository employeeRepository,
            LeaveCalculationService leaveCalculationService) {

        this.leaveRequestRepository = leaveRequestRepository;
        this.employeeRepository = employeeRepository;
        this.leaveCalculationService = leaveCalculationService;
    }

    // CREATE LEAVE REQUEST

    @Transactional
    public LeaveResponseDto createLeaveRequest(
            CreateLeaveRequestDto request) {

        // Lock employee to prevent concurrent balance checks
        Employee employee = employeeRepository
                .findByIdForUpdate(request.employeeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with ID: " + request.employeeId()
                ));

        validateDates(request.startDate(), request.endDate());

        // Calculate weekdays
        int totalDays = leaveCalculationService.calculateLeaveDays(
                request.startDate(),
                request.endDate()
        );

        if (totalDays == 0) {
            throw new BusinessRuleException(
                    "Leave request must contain at least one working day"
            );
        }

        // Check overlapping requests
        boolean overlapping = leaveRequestRepository
                .existsByEmployee_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        employee.getId(),
                        ACTIVE_STATUSES,
                        request.endDate(),
                        request.startDate()
                );

        if (overlapping) {
            throw new BusinessRuleException(
                    "Employee already has an overlapping pending or approved leave request"
            );
        }

        // Calculate available annual balance
        int year = request.startDate().getYear();

        LocalDate yearStart = LocalDate.of(year, 1, 1);
        LocalDate yearEnd = LocalDate.of(year, 12, 31);

        Long reservedDays = leaveRequestRepository.calculateReservedLeaveDays(
                employee.getId(),
                ACTIVE_STATUSES,
                yearStart,
                yearEnd
        );

        int remainingDays = employee.getAnnualLeaveAllowance()
                - reservedDays.intValue();

        if (totalDays > remainingDays) {
            throw new BusinessRuleException(
                    "Insufficient leave balance. Available: "
                            + remainingDays
                            + ", requested: "
                            + totalDays
            );
        }

        LeaveRequest leaveRequest = new LeaveRequest(
                employee,
                request.startDate(),
                request.endDate(),
                totalDays,
                request.reason()
        );

        LeaveRequest savedRequest =
                leaveRequestRepository.save(leaveRequest);

        return mapToResponse(savedRequest);
    }

    // VALIDATE DATES

    private void validateDates(
            LocalDate startDate,
            LocalDate endDate) {

        LocalDate today = LocalDate.now();

        if (startDate == null || endDate == null) {
            throw new BusinessRuleException(
                    "Start date and end date are required"
            );
        }

        if (startDate.isAfter(endDate)) {
            throw new BusinessRuleException(
                    "Start date cannot be after end date"
            );
        }

        if (startDate.isBefore(today)) {
            throw new BusinessRuleException(
                    "Leave requests cannot be submitted for past dates"
            );
        }

        if (startDate.getYear() != endDate.getYear()) {
            throw new BusinessRuleException(
                    "Leave requests must fall within one calendar year"
            );
        }
    }

    // GET LEAVE REQUEST BY ID

    @Transactional(readOnly = true)
    public LeaveResponseDto getLeaveRequest(Long id) {

        LeaveRequest leaveRequest = leaveRequestRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Leave request not found with ID: " + id
                ));

        return mapToResponse(leaveRequest);
    }

    // APPROVE OR REJECT LEAVE REQUEST

    @Transactional
    public LeaveResponseDto decideLeaveRequest(
            Long id,
            LeaveDecisionDto decisionDto) {

        LeaveRequest leaveRequest = leaveRequestRepository
                .findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Leave request not found with ID: " + id
                ));

        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw new BusinessRuleException(
                    "Only pending leave requests can be approved or rejected"
            );
        }

        if (decisionDto.decision() != LeaveStatus.APPROVED
                && decisionDto.decision() != LeaveStatus.REJECTED) {
            throw new BusinessRuleException(
                    "Decision must be APPROVED or REJECTED"
            );
        }

        leaveRequest.makeDecision(
                decisionDto.decision(),
                decisionDto.managerComment()
        );

        LeaveRequest updatedRequest =
                leaveRequestRepository.save(leaveRequest);

        return mapToResponse(updatedRequest);
    }

    // LIST EMPLOYEE LEAVE REQUESTS

    @Transactional(readOnly = true)
    public PageResponseDto<LeaveResponseDto> getEmployeeLeaveRequests(
            Long employeeId,
            Pageable pageable) {

        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException(
                    "Employee not found with ID: " + employeeId
            );
        }

        Page<LeaveRequest> requests =
                leaveRequestRepository.findByEmployee_Id(
                        employeeId,
                        pageable
                );

        List<LeaveResponseDto> content = requests.getContent()
                .stream()
                .map(this::mapToResponse)
                .toList();

        return new PageResponseDto<>(
                content,
                requests.getNumber(),
                requests.getSize(),
                requests.getTotalElements(),
                requests.getTotalPages(),
                requests.isFirst(),
                requests.isLast()
        );
    }

    // ENTITY TO DTO MAPPING

    private LeaveResponseDto mapToResponse(LeaveRequest request) {

        Employee employee = request.getEmployee();

        return new LeaveResponseDto(
                request.getId(),
                employee.getId(),
                employee.getFirstName() + " " + employee.getLastName(),
                request.getStartDate(),
                request.getEndDate(),
                request.getTotalDays(),
                request.getReason(),
                request.getStatus(),
                request.getDecisionComment(),
                request.getCreatedAt(),
                request.getDecidedAt()
        );
    }
}