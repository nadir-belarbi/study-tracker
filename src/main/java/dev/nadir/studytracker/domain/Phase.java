package dev.nadir.studytracker.domain;

public record Phase(
        long id,
        int phaseNumber,
        String title,
        String dateRangeLabel,
        String focusSummary,
        String gateDescription,
        boolean sideTrack,
        String repoUrl,
        String liveUrl,
        String writeupUrl,
        boolean gateCompleted
) {
}
