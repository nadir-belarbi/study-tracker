package dev.nadir.studytracker.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record StreakSummary(
        int currentStreakDays,
        int longestStreakDays,
        int totalActiveDays,
        BigDecimal totalHoursLogged,
        LocalDate lastActiveDate
) {
}
