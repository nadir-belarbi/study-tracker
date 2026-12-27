package dev.nadir.studytracker.domain;

import java.time.LocalDate;

public record DawExam(
        long id,
        String subject,
        String title,
        LocalDate examDate,
        String notes
) {

    public LocalDate prepWindowStart() {
        return examDate.minusDays(10);
    }

    public LocalDate bufferWindowStart() {
        return examDate.plusDays(1);
    }

    public LocalDate bufferWindowEnd() {
        return examDate.plusDays(7);
    }
}
