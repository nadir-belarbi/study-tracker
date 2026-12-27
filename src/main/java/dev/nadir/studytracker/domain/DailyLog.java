package dev.nadir.studytracker.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyLog(
        long id,
        LocalDate logDate,
        Long weekId,
        Integer weekNumber,
        BigDecimal hoursStudied,
        String shipped,
        String blockers,
        String nextStep
) {
}
