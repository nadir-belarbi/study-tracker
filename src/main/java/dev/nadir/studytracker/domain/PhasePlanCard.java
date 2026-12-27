package dev.nadir.studytracker.domain;

import java.util.List;

public record PhasePlanCard(
        Phase phase,
        List<StudyWeek> weeks,
        List<GateItem> gateItems,
        List<ResourceItem> resources,
        int completedWeeks,
        int totalWeeks,
        int completedGateItems,
        int totalGateItems,
        int progressPercent
) {
}
