package com.crowninteractive.leavemanagement.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.LocalDateTime;
import java.time.LocalDate;

@Entity
@Table(name = "leave_requests")
public class LeaveRequest {

    @Getter
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Getter
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Getter
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Getter
    @Column(name = "total_days", nullable = false)
    private Integer totalDays;

    @Getter
    @Column(nullable = false, length = 500)
    private String reason;

    @Getter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveStatus status = LeaveStatus.PENDING;

    @Getter
    @Column(name = "decision_comment", length = 500)
    private String decisionComment;

    @Getter
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Getter
    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Version
    private Long version;

    protected LeaveRequest() {
        // Required by JPA
    }

    public LeaveRequest(Employee employee,
                        LocalDate startDate,
                        LocalDate endDate,
                        Integer totalDays,
                        String reason) {

        this.employee = employee;
        this.startDate = startDate;
        this.endDate = endDate;
        this.totalDays = totalDays;
        this.reason = reason;
        this.createdAt = LocalDateTime.now();
    }

    public void makeDecision(LeaveStatus decision, String comment) {

        if (this.status != LeaveStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending leave requests can be decided"
            );
        }

        if (decision != LeaveStatus.APPROVED &&
                decision != LeaveStatus.REJECTED) {
            throw new IllegalArgumentException(
                    "Decision must be APPROVED or REJECTED"
            );
        }

        this.status = decision;
        this.decisionComment = comment;
        this.decidedAt = LocalDateTime.now();
    }

}