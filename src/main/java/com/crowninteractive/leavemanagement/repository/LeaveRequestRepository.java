package com.crowninteractive.leavemanagement.repository;

import com.crowninteractive.leavemanagement.entity.LeaveRequest;
import com.crowninteractive.leavemanagement.entity.LeaveStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

public interface LeaveRequestRepository
        extends JpaRepository<LeaveRequest, Long> {

    // Find requests belonging to an employee with pagination
    Page<LeaveRequest> findByEmployee_Id(
            Long employeeId,
            Pageable pageable
    );

    // Check overlapping pending or approved requests
    boolean existsByEmployee_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long employeeId,
            Collection<LeaveStatus> statuses,
            LocalDate endDate,
            LocalDate startDate
    );

    // Calculate leave days already reserved in a calendar year
    @Query("""
        SELECT COALESCE(SUM(l.totalDays), 0)
        FROM LeaveRequest l
        WHERE l.employee.id = :employeeId
        AND l.status IN :statuses
        AND l.startDate >= :yearStart
        AND l.startDate <= :yearEnd
        """)
    Long calculateReservedLeaveDays(
            @Param("employeeId") Long employeeId,
            @Param("statuses") Collection<LeaveStatus> statuses,
            @Param("yearStart") LocalDate yearStart,
            @Param("yearEnd") LocalDate yearEnd
    );

    // Lock an individual request while making a decision
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM LeaveRequest l WHERE l.id = :id")
    Optional<LeaveRequest> findByIdForUpdate(@Param("id") Long id);
}