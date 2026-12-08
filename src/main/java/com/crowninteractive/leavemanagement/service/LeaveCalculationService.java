package com.crowninteractive.leavemanagement.service;

import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;

@Service
public class LeaveCalculationService {

    public int calculateLeaveDays(
            LocalDate startDate,
            LocalDate endDate) {

        int totalDays = 0;

        LocalDate currentDate = startDate;

        while (!currentDate.isAfter(endDate)) {

            DayOfWeek dayOfWeek = currentDate.getDayOfWeek();

            if (dayOfWeek != DayOfWeek.SATURDAY &&
                    dayOfWeek != DayOfWeek.SUNDAY) {

                totalDays++;
            }

            currentDate = currentDate.plusDays(1);
        }

        return totalDays;
    }
}