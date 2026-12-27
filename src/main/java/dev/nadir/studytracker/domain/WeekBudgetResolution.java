package dev.nadir.studytracker.domain;

import java.math.BigDecimal;
import java.util.List;

public record WeekBudgetResolution(
        StudyWeek week,
        WeekMode mode,
        BigDecimal effectiveBudgetHours,
        List<DawExam> matchingExams,
        String explanation
) {
}
