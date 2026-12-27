package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.GateItem;
import dev.nadir.studytracker.domain.Phase;
import dev.nadir.studytracker.domain.PhasePlanCard;
import dev.nadir.studytracker.domain.PlanOverview;
import dev.nadir.studytracker.domain.ResourceItem;
import dev.nadir.studytracker.domain.ResourceStatus;
import dev.nadir.studytracker.domain.StudentSettings;
import dev.nadir.studytracker.domain.StudyWeek;
import dev.nadir.studytracker.repository.PlanRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanService {

    private final PlanRepository planRepository;

    public PlanService(PlanRepository planRepository) {
        this.planRepository = planRepository;
    }

    @Transactional(readOnly = true)
    public PlanOverview loadOverview() {
        StudentSettings settings = planRepository.getSettings();
        List<Phase> phases = planRepository.findAllPhases();
        Map<Long, List<StudyWeek>> weeksByPhase = planRepository.findAllWeeks().stream()
                .collect(Collectors.groupingBy(StudyWeek::phaseId));
        Map<Long, List<GateItem>> gatesByPhase = planRepository.findAllGateItems().stream()
                .collect(Collectors.groupingBy(GateItem::phaseId));
        Map<Long, List<ResourceItem>> resourcesByPhase = planRepository.findAllResources().stream()
                .collect(Collectors.groupingBy(ResourceItem::phaseId));

        List<PhasePlanCard> coreCards = new ArrayList<>();
        List<PhasePlanCard> sideCards = new ArrayList<>();

        int completedCoreWeeks = 0;
        int totalCoreWeeks = 0;
        int completedCoreGates = 0;
        int totalCoreGates = 0;
        int completedCoreResources = 0;
        int totalCoreResources = 0;

        for (Phase phase : phases) {
            List<StudyWeek> weeks = weeksByPhase.getOrDefault(phase.id(), List.of());
            List<GateItem> gateItems = gatesByPhase.getOrDefault(phase.id(), List.of());
            List<ResourceItem> resources = resourcesByPhase.getOrDefault(phase.id(), List.of());

            int doneWeeks = (int) weeks.stream().filter(StudyWeek::completed).count();
            int doneGates = (int) gateItems.stream().filter(GateItem::completed).count();
            int doneResources = (int) resources.stream()
                    .filter(r -> r.status() == ResourceStatus.DONE)
                    .count();

            int unitsTotal = weeks.size() + gateItems.size();
            int unitsDone = doneWeeks + doneGates;
            if (unitsTotal == 0 && !resources.isEmpty()) {
                unitsTotal = resources.size();
                unitsDone = doneResources;
            }
            int progress = unitsTotal == 0 ? 0 : Math.round((unitsDone * 100.0f) / unitsTotal);

            PhasePlanCard card = new PhasePlanCard(
                    phase,
                    weeks,
                    gateItems,
                    resources,
                    doneWeeks,
                    weeks.size(),
                    doneGates,
                    gateItems.size(),
                    progress
            );

            if (phase.sideTrack()) {
                sideCards.add(card);
            } else {
                coreCards.add(card);
                completedCoreWeeks += doneWeeks;
                totalCoreWeeks += weeks.size();
                totalCoreGates++;
                if (phase.gateCompleted() || (!gateItems.isEmpty() && doneGates == gateItems.size())) {
                    completedCoreGates++;
                }
                completedCoreResources += doneResources;
                totalCoreResources += resources.size();
            }
        }

        int overallUnitsTotal = totalCoreWeeks + (totalCoreGates * 2);
        int overallUnitsDone = completedCoreWeeks + (completedCoreGates * 2);
        int overallPercent = overallUnitsTotal == 0
                ? 0
                : Math.round((overallUnitsDone * 100.0f) / overallUnitsTotal);

        return new PlanOverview(
                settings,
                coreCards,
                sideCards,
                completedCoreWeeks,
                totalCoreWeeks,
                completedCoreGates,
                totalCoreGates,
                completedCoreResources,
                totalCoreResources,
                overallPercent
        );
    }

    @Transactional
    public void updateSettings(
            String studentName,
            String careerGoal,
            BigDecimal termWeeklyHours,
            BigDecimal summerWeeklyHours,
            BigDecimal examPrepWeeklyHours,
            int expectedSlippageWeeks,
            String githubUsername
    ) {
        planRepository.updateSettings(
                studentName.trim(),
                careerGoal.trim(),
                termWeeklyHours,
                summerWeeklyHours,
                examPrepWeeklyHours,
                expectedSlippageWeeks,
                githubUsername.trim()
        );
    }

    @Transactional
    public void updatePhase(
            long phaseId,
            String title,
            String dateRangeLabel,
            String focusSummary,
            String gateDescription
    ) {
        int rows = planRepository.updatePhasePlanFields(
                phaseId,
                title.trim(),
                dateRangeLabel.trim(),
                focusSummary.trim(),
                gateDescription.trim()
        );
        if (rows == 0) {
            throw new NoSuchElementException("Phase not found: " + phaseId);
        }
    }

    @Transactional
    public void updateWeek(
            long weekId,
            LocalDate startDate,
            LocalDate endDate,
            String focusTopics,
            String deliverableTarget,
            boolean completed
    ) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required.");
        }
        if (!endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("End date must be after start date.");
        }

        List<StudyWeek> allWeeks = planRepository.findAllWeeks();
        boolean exists = false;
        for (StudyWeek other : allWeeks) {
            if (other.id() == weekId) {
                exists = true;
                continue;
            }
            if (!endDate.isBefore(other.startDate()) && !startDate.isAfter(other.endDate())) {
                throw new IllegalArgumentException(
                        "Week dates overlap with Week " + other.weekNumber()
                                + " (" + other.startDate() + " → " + other.endDate() + ")."
                );
            }
        }
        if (!exists) {
            throw new NoSuchElementException("Study week not found: " + weekId);
        }

        int rows = planRepository.updateWeek(
                weekId,
                startDate,
                endDate,
                focusTopics.trim(),
                deliverableTarget.trim(),
                completed
        );
        if (rows == 0) {
            throw new NoSuchElementException("Study week not found: " + weekId);
        }
    }

    @Transactional
    public void toggleWeekCompleted(long weekId) {
        int rows = planRepository.toggleWeekCompleted(weekId);
        if (rows == 0) {
            throw new NoSuchElementException("Study week not found: " + weekId);
        }
    }
}
