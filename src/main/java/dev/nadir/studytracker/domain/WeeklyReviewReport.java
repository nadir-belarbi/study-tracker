package dev.nadir.studytracker.domain;

import java.math.BigDecimal;
import java.util.List;

public record WeeklyReviewReport(
        StudyWeek selectedWeek,
        Phase phase,
        WeekBudgetResolution budget,
        BigDecimal loggedHours,
        BigDecimal hoursDelta,
        int budgetPercent,
        int completedPhaseGates,
        int totalPhaseGates,
        boolean phaseGatePassed,
        int completedCoreWeeks,
        int elapsedScheduledWeeks,
        int slippageWeeks,
        int expectedSlippageToleranceWeeks,
        String verdictLabel,
        boolean onTrack,
        String recoveryGuidance,
        List<DailyLog> weekLogs,
        List<StudyWeek> allWeeks
) {
}
