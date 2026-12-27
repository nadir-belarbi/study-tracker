package dev.nadir.studytracker.domain;

import java.util.List;

public record PlanOverview(
        StudentSettings settings,
        List<PhasePlanCard> corePhases,
        List<PhasePlanCard> sideTrackPhases,
        int completedCoreWeeks,
        int totalCoreWeeks,
        int completedCoreGates,
        int totalCoreGates,
        int completedCoreResources,
        int totalCoreResources,
        int overallProgressPercent
) {
}
