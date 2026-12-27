package dev.nadir.studytracker.domain;

public record GateItem(
        long id,
        long phaseId,
        int sortOrder,
        String label,
        boolean completed
) {
}
