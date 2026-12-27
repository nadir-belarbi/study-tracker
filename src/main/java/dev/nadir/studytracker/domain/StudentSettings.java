package dev.nadir.studytracker.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record StudentSettings(
        long id,
        String studentName,
        String programLabel,
        String graduationLabel,
        String careerGoal,
        BigDecimal termWeeklyHours,
        BigDecimal summerWeeklyHours,
        BigDecimal examPrepWeeklyHours,
        LocalDate summerStartDate,
        LocalDate summerEndDate,
        LocalDate planStartDate,
        int expectedSlippageWeeks,
        String priorityOrder,
        String githubUsername
) {

    public BigDecimal baseBudgetForWeek(LocalDate weekStart, LocalDate weekEnd) {
        boolean overlapsSummer = !weekEnd.isBefore(summerStartDate) && !weekStart.isAfter(summerEndDate);
        return overlapsSummer ? summerWeeklyHours : termWeeklyHours;
    }
}
