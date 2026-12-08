package com.crowninteractive.leavemanagement.service;

import com.crowninteractive.leavemanagement.dto.CreateLeaveRequestDto;
import com.crowninteractive.leavemanagement.dto.LeaveDecisionDto;
import com.crowninteractive.leavemanagement.entity.Employee;
import com.crowninteractive.leavemanagement.entity.LeaveRequest;
import com.crowninteractive.leavemanagement.entity.LeaveStatus;
import com.crowninteractive.leavemanagement.exception.BusinessRuleException;
import com.crowninteractive.leavemanagement.exception.ResourceNotFoundException;
import com.crowninteractive.leavemanagement.repository.EmployeeRepository;
import com.crowninteractive.leavemanagement.repository.LeaveRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LeaveRequestServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private LeaveCalculationService leaveCalculationService;

    @InjectMocks
    private LeaveRequestService leaveRequestService;

    private Employee employee;

    private LocalDate start;
    private LocalDate end;

    @BeforeEach
    void setUp() {
        int nextYear = LocalDate.now().getYear() + 1;
        start = LocalDate.of(nextYear, 3, 1);
        end = LocalDate.of(nextYear, 3, 5);

        // Employee is a JPA entity (protected constructor, no setters) -> so it is mocked
        employee = mock(Employee.class);
        lenient().when(employee.getId()).thenReturn(1L);
        lenient().when(employee.getFirstName()).thenReturn("John");
        lenient().when(employee.getLastName()).thenReturn("Kamau");
        lenient().when(employee.getAnnualLeaveAllowance()).thenReturn(20);
    }

    // createLeaveRequest
    @Test
    void shouldCreateLeaveRequestSuccessfully() {
        CreateLeaveRequestDto request =
                new CreateLeaveRequestDto(1L, start, end, "Annual vacation");

        when(employeeRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(employee));

        when(leaveCalculationService.calculateLeaveDays(start, end))
                .thenReturn(5);

        when(leaveRequestRepository
                .existsByEmployee_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        eq(1L), anyList(), eq(end), eq(start)))
                .thenReturn(false);

        when(leaveRequestRepository.calculateReservedLeaveDays(
                eq(1L), anyList(), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(0L);

        when(leaveRequestRepository.save(any(LeaveRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = leaveRequestService.createLeaveRequest(request);

        assertNotNull(result);
        assertEquals(1L, result.employeeId());
        assertEquals("John Kamau", result.employeeName());
        assertEquals(5, result.totalDays());
        assertEquals(LeaveStatus.PENDING, result.status());

        verify(employeeRepository).findByIdForUpdate(1L);
        verify(leaveRequestRepository).save(any(LeaveRequest.class));
    }

    @Test
    void shouldThrowExceptionWhenEmployeeDoesNotExist() {
        CreateLeaveRequestDto request =
                new CreateLeaveRequestDto(999L, start, end, "Annual vacation");

        when(employeeRepository.findByIdForUpdate(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> leaveRequestService.createLeaveRequest(request)
        );

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldRejectStartDateAfterEndDate() {
        CreateLeaveRequestDto request =
                new CreateLeaveRequestDto(1L, end, start, "Invalid dates");

        when(employeeRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(employee));

        assertThrows(
                BusinessRuleException.class,
                () -> leaveRequestService.createLeaveRequest(request)
        );

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldRejectPastLeaveDates() {
        LocalDate yesterday = LocalDate.now().minusDays(1);

        CreateLeaveRequestDto request =
                new CreateLeaveRequestDto(1L, yesterday, yesterday, "Past leave");

        when(employeeRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(employee));

        assertThrows(
                BusinessRuleException.class,
                () -> leaveRequestService.createLeaveRequest(request)
        );

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldRejectLeaveSpanningTwoCalendarYears() {
        LocalDate decemberEnd = LocalDate.of(start.getYear(), 12, 30);
        LocalDate januaryStart = LocalDate.of(start.getYear() + 1, 1, 2);

        CreateLeaveRequestDto request = new CreateLeaveRequestDto(
                1L, decemberEnd, januaryStart, "Year end break");

        when(employeeRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(employee));

        assertThrows(
                BusinessRuleException.class,
                () -> leaveRequestService.createLeaveRequest(request)
        );

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldRejectWeekendOnlyLeaveRequest() {
        CreateLeaveRequestDto request =
                new CreateLeaveRequestDto(1L, start, end, "Weekend leave");

        when(employeeRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(employee));

        // Zero working days in the range, e.g. Saturday to Sunday
        when(leaveCalculationService.calculateLeaveDays(start, end))
                .thenReturn(0);

        assertThrows(
                BusinessRuleException.class,
                () -> leaveRequestService.createLeaveRequest(request)
        );

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldRejectOverlappingLeaveRequest() {
        CreateLeaveRequestDto request =
                new CreateLeaveRequestDto(1L, start, end, "Overlapping leave");

        when(employeeRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(employee));

        when(leaveCalculationService.calculateLeaveDays(start, end))
                .thenReturn(5);

        when(leaveRequestRepository
                .existsByEmployee_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        eq(1L), anyList(), eq(end), eq(start)))
                .thenReturn(true);

        assertThrows(
                BusinessRuleException.class,
                () -> leaveRequestService.createLeaveRequest(request)
        );

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldRejectRequestWhenAnnualLeaveBalanceIsInsufficient() {
        CreateLeaveRequestDto request =
                new CreateLeaveRequestDto(1L, start, end, "Annual vacation");

        when(employeeRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(employee));

        // 8 days requested, 15 already reserved, allowance 20 -> only 5 left
        when(leaveCalculationService.calculateLeaveDays(start, end))
                .thenReturn(8);

        when(leaveRequestRepository
                .existsByEmployee_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        eq(1L), anyList(), eq(end), eq(start)))
                .thenReturn(false);

        when(leaveRequestRepository.calculateReservedLeaveDays(
                eq(1L), anyList(), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(15L);

        assertThrows(
                BusinessRuleException.class,
                () -> leaveRequestService.createLeaveRequest(request)
        );

        verify(leaveRequestRepository, never()).save(any());
    }

    //  getLeaveRequest
    @Test
    void shouldRetrieveExistingLeaveRequest() {
        LeaveRequest leaveRequest = createPendingLeaveRequest();

        when(leaveRequestRepository.findById(1L))
                .thenReturn(Optional.of(leaveRequest));

        var result = leaveRequestService.getLeaveRequest(1L);

        assertNotNull(result);
        assertEquals(LeaveStatus.PENDING, result.status());
        assertEquals(1L, result.employeeId());
    }

    @Test
    void shouldThrowWhenLeaveRequestDoesNotExist() {
        when(leaveRequestRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> leaveRequestService.getLeaveRequest(999L)
        );
    }

    // decideLeaveRequest
    @Test
    void shouldApprovePendingLeaveRequest() {
        LeaveRequest leaveRequest = createPendingLeaveRequest();

        when(leaveRequestRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(leaveRequest));

        when(leaveRequestRepository.save(any(LeaveRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        LeaveDecisionDto decision =
                new LeaveDecisionDto(LeaveStatus.APPROVED, "Approved by manager");

        var result = leaveRequestService.decideLeaveRequest(1L, decision);

        assertEquals(LeaveStatus.APPROVED, result.status());
        assertEquals("Approved by manager", result.decisionComment());
        verify(leaveRequestRepository).save(leaveRequest);
    }

    @Test
    void shouldRejectPendingLeaveRequest() {
        LeaveRequest leaveRequest = createPendingLeaveRequest();

        when(leaveRequestRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(leaveRequest));

        when(leaveRequestRepository.save(any(LeaveRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        LeaveDecisionDto decision =
                new LeaveDecisionDto(LeaveStatus.REJECTED, "Insufficient team coverage");

        var result = leaveRequestService.decideLeaveRequest(1L, decision);

        assertEquals(LeaveStatus.REJECTED, result.status());
        assertEquals("Insufficient team coverage", result.decisionComment());
    }

    @Test
    void shouldThrowWhenDecidingUnknownLeaveRequest() {
        when(leaveRequestRepository.findByIdForUpdate(999L))
                .thenReturn(Optional.empty());

        LeaveDecisionDto decision =
                new LeaveDecisionDto(LeaveStatus.APPROVED, "Approve");

        assertThrows(
                ResourceNotFoundException.class,
                () -> leaveRequestService.decideLeaveRequest(999L, decision)
        );
    }

    @Test
    void shouldNotDecideAlreadyApprovedRequest() {
        LeaveRequest leaveRequest = createPendingLeaveRequest();
        leaveRequest.makeDecision(LeaveStatus.APPROVED, "Already approved");

        when(leaveRequestRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(leaveRequest));

        LeaveDecisionDto decision =
                new LeaveDecisionDto(LeaveStatus.REJECTED, "Reject");

        assertThrows(
                BusinessRuleException.class,
                () -> leaveRequestService.decideLeaveRequest(1L, decision)
        );

        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void shouldRejectPendingAsDecision() {
        LeaveRequest leaveRequest = createPendingLeaveRequest();

        when(leaveRequestRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(leaveRequest));

        LeaveDecisionDto decision =
                new LeaveDecisionDto(LeaveStatus.PENDING, "Invalid");

        assertThrows(
                BusinessRuleException.class,
                () -> leaveRequestService.decideLeaveRequest(1L, decision)
        );

        verify(leaveRequestRepository, never()).save(any());
    }

    // getEmployeeLeaveRequests
    @Test
    void shouldListEmployeeLeaveRequests() {
        LeaveRequest leaveRequest = createPendingLeaveRequest();

        Page<LeaveRequest> page = new PageImpl<>(
                List.of(leaveRequest),
                PageRequest.of(0, 10),
                1
        );

        when(employeeRepository.existsById(1L)).thenReturn(true);

        when(leaveRequestRepository.findByEmployee_Id(eq(1L), any(Pageable.class)))
                .thenReturn(page);

        var result = leaveRequestService.getEmployeeLeaveRequests(
                1L, PageRequest.of(0, 10)
        );

        assertEquals(1, result.totalElements());
        assertEquals(1, result.content().size());
    }

    @Test
    void shouldThrowWhenListingRequestsForUnknownEmployee() {
        when(employeeRepository.existsById(999L)).thenReturn(false);

        assertThrows(
                ResourceNotFoundException.class,
                () -> leaveRequestService.getEmployeeLeaveRequests(
                        999L, PageRequest.of(0, 10))
        );

        verifyNoInteractions(leaveRequestRepository);
    }

    // helpers
    private LeaveRequest createPendingLeaveRequest() {
        return new LeaveRequest(employee, start, end, 5, "Annual vacation");
    }
}