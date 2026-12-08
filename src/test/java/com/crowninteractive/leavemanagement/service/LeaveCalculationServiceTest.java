package com.crowninteractive.leavemanagement.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LeaveCalculationServiceTest {

    private LeaveCalculationService calculationService;

    @BeforeEach
    void setUp() {
        calculationService = new LeaveCalculationService();
    }

    @Test
    void shouldCalculateFiveWorkingDays() {

        LocalDate start = LocalDate.of(2026, 12, 14);
        LocalDate end = LocalDate.of(2026, 12, 18);

        int result = calculationService.calculateLeaveDays(start, end);

        assertEquals(5, result);
    }

    @Test
    void shouldExcludeWeekends() {

        LocalDate start = LocalDate.of(2026, 12, 18);
        LocalDate end = LocalDate.of(2026, 12, 21);

        int result = calculationService.calculateLeaveDays(start, end);

        assertEquals(2, result);
    }

    @Test
    void shouldReturnZeroForWeekendOnly() {

        LocalDate start = LocalDate.of(2026, 12, 19);
        LocalDate end = LocalDate.of(2026, 12, 20);

        int result = calculationService.calculateLeaveDays(start, end);

        assertEquals(0, result);
    }

    @Test
    void shouldCalculateOneWorkingDay() {

        LocalDate date = LocalDate.of(2026, 12, 14);

        int result = calculationService.calculateLeaveDays(date, date);

        assertEquals(1, result);
    }
}