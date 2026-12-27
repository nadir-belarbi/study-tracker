package dev.nadir.studytracker.domain;

import java.time.LocalDate;

public record StudyWeek(
        long id,
        long phaseId,
        int weekNumber,
        LocalDate startDate,
        LocalDate endDate,
        String focusTopics,
        String deliverableTarget,
        boolean completed
) {
}
