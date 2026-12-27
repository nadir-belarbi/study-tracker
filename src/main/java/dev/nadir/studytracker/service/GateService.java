package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.GateItem;
import dev.nadir.studytracker.domain.Phase;
import dev.nadir.studytracker.repository.GateRepository;
import dev.nadir.studytracker.repository.PlanRepository;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GateService {

    private final PlanRepository planRepository;
    private final GateRepository gateRepository;
    private final UrlPolicyValidator urlPolicyValidator;

    public GateService(
            PlanRepository planRepository,
            GateRepository gateRepository,
            UrlPolicyValidator urlPolicyValidator
    ) {
        this.planRepository = planRepository;
        this.gateRepository = gateRepository;
        this.urlPolicyValidator = urlPolicyValidator;
    }

    @Transactional(readOnly = true)
    public List<PhaseGateSection> loadGateSections() {
        List<Phase> phases = planRepository.findAllPhases();
        Map<Long, List<GateItem>> itemsByPhase = planRepository.findAllGateItems().stream()
                .collect(Collectors.groupingBy(GateItem::phaseId));

        return phases.stream()
                .map(phase -> {
                    List<GateItem> items = itemsByPhase.getOrDefault(phase.id(), List.of());
                    int done = (int) items.stream().filter(GateItem::completed).count();
                    boolean passed = phase.gateCompleted() || (!items.isEmpty() && done == items.size());
                    int pct = items.isEmpty()
                            ? (phase.gateCompleted() ? 100 : 0)
                            : Math.round((done * 100.0f) / items.size());
                    return new PhaseGateSection(phase, items, done, items.size(), pct, passed);
                })
                .toList();
    }

    @Transactional
    public void toggleChecklistItem(long itemId) {
        int rows = gateRepository.toggleItem(itemId);
        if (rows == 0) {
            throw new NoSuchElementException("Gate checklist item not found: " + itemId);
        }
    }

    @Transactional
    public void addChecklistItem(long phaseId, String label) {
        if (planRepository.findPhaseById(phaseId).isEmpty()) {
            throw new NoSuchElementException("Phase not found: " + phaseId);
        }
        gateRepository.addItem(phaseId, label.trim());
    }

    @Transactional
    public void deleteChecklistItem(long itemId) {
        int rows = gateRepository.deleteItem(itemId);
        if (rows == 0) {
            throw new NoSuchElementException("Gate checklist item not found: " + itemId);
        }
    }

    @Transactional
    public void saveEvidenceAndSignOff(
            long phaseId,
            String repoUrl,
            String liveUrl,
            String writeupUrl,
            boolean gateCompleted
    ) {
        String safeRepo = urlPolicyValidator.validateOptionalHttpUrl(repoUrl);
        String safeLive = urlPolicyValidator.validateOptionalHttpUrl(liveUrl);
        String safeWriteup = urlPolicyValidator.validateOptionalHttpUrl(writeupUrl);

        int rows = gateRepository.updatePhaseEvidence(
                phaseId,
                safeRepo,
                safeLive,
                safeWriteup,
                gateCompleted
        );
        if (rows == 0) {
            throw new NoSuchElementException("Phase not found: " + phaseId);
        }
    }

    public record PhaseGateSection(
            Phase phase,
            List<GateItem> items,
            int completedCount,
            int totalCount,
            int progressPercent,
            boolean gatePassed
    ) {
    }
}
