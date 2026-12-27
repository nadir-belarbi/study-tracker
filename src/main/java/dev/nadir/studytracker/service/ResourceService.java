package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.Phase;
import dev.nadir.studytracker.domain.ResourceItem;
import dev.nadir.studytracker.domain.ResourceStatus;
import dev.nadir.studytracker.repository.PlanRepository;
import dev.nadir.studytracker.repository.ResourceRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResourceService {

    private final ResourceRepository resourceRepository;
    private final PlanRepository planRepository;
    private final UrlPolicyValidator urlPolicyValidator;

    public ResourceService(
            ResourceRepository resourceRepository,
            PlanRepository planRepository,
            UrlPolicyValidator urlPolicyValidator
    ) {
        this.resourceRepository = resourceRepository;
        this.planRepository = planRepository;
        this.urlPolicyValidator = urlPolicyValidator;
    }

    @Transactional(readOnly = true)
    public ResourceBoard loadBoard(Long phaseFilter, ResourceStatus statusFilter) {
        List<Phase> phases = planRepository.findAllPhases();
        Map<Long, Phase> phaseById = phases.stream()
                .collect(Collectors.toMap(Phase::id, Function.identity()));

        List<ResourceItem> allResources = planRepository.findAllResources();
        List<ResourceItem> filtered = resourceRepository.findFiltered(phaseFilter, statusFilter);

        int todoCount = (int) allResources.stream().filter(r -> r.status() == ResourceStatus.TODO).count();
        int doingCount = (int) allResources.stream().filter(r -> r.status() == ResourceStatus.DOING).count();
        int doneCount = (int) allResources.stream().filter(r -> r.status() == ResourceStatus.DONE).count();
        BigDecimal totalHours = allResources.stream()
                .map(ResourceItem::hoursSpent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<ResourceRow> rows = filtered.stream()
                .map(item -> new ResourceRow(item, phaseById.get(item.phaseId())))
                .toList();

        return new ResourceBoard(
                rows,
                phases,
                phaseFilter,
                statusFilter,
                todoCount,
                doingCount,
                doneCount,
                totalHours
        );
    }

    @Transactional
    public void addResource(
            long phaseId,
            String title,
            String url,
            String category,
            ResourceStatus status,
            BigDecimal hoursSpent,
            String notes
    ) {
        Phase phase = planRepository.findPhaseById(phaseId)
                .orElseThrow(() -> new NoSuchElementException("Phase not found: " + phaseId));
        String safeUrl = urlPolicyValidator.validateRequiredHttpUrl(url);
        resourceRepository.create(
                phaseId,
                title.trim(),
                safeUrl,
                category.trim(),
                status,
                hoursSpent,
                notes == null ? "" : notes.trim(),
                phase.sideTrack()
        );
    }

    @Transactional
    public void updateResource(
            long id,
            String title,
            String url,
            String category,
            ResourceStatus status,
            BigDecimal hoursSpent,
            String notes
    ) {
        String safeUrl = urlPolicyValidator.validateRequiredHttpUrl(url);
        int rows = resourceRepository.update(
                id,
                title.trim(),
                safeUrl,
                category.trim(),
                status,
                hoursSpent,
                notes == null ? "" : notes.trim()
        );
        if (rows == 0) {
            throw new NoSuchElementException("Resource not found: " + id);
        }
    }

    @Transactional
    public void deleteResource(long id) {
        int rows = resourceRepository.delete(id);
        if (rows == 0) {
            throw new NoSuchElementException("Resource not found: " + id);
        }
    }

    public record ResourceRow(ResourceItem item, Phase phase) {
    }

    public record ResourceBoard(
            List<ResourceRow> rows,
            List<Phase> phases,
            Long selectedPhaseId,
            ResourceStatus selectedStatus,
            int todoCount,
            int doingCount,
            int doneCount,
            BigDecimal totalResourceHours
    ) {
    }
}
