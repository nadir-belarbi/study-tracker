package dev.nadir.studytracker.domain;

import java.math.BigDecimal;

public record ResourceItem(
        long id,
        long phaseId,
        String title,
        String url,
        String category,
        ResourceStatus status,
        BigDecimal hoursSpent,
        String notes,
        boolean optionalResource
) {
}
