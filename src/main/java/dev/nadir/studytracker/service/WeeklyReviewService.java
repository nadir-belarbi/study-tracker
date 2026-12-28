package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.DailyLog;
import dev.nadir.studytracker.domain.DawExam;
import dev.nadir.studytracker.domain.GateItem;
import dev.nadir.studytracker.domain.Phase;
import dev.nadir.studytracker.domain.StudentSettings;
import dev.nadir.studytracker.domain.StudyWeek;
import dev.nadir.studytracker.domain.WeekBudgetResolution;
import dev.nadir.studytracker.domain.WeekMode;
import dev.nadir.studytracker.domain.WeeklyReviewReport;
import dev.nadir.studytracker.repository.DailyLogRepository;
import dev.nadir.studytracker.repository.ExamRepository;
import dev.nadir.studytracker.repository.PlanRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WeeklyReviewService {

    private final PlanRepository planRepository;
    private final DailyLogRepository dailyLogRepository;
    private final ExamRepository examRepository;
    private final ExamProtocolEngine examProtocolEngine;
    private final Clock clock;

    public WeeklyReviewService(
            PlanRepository planRepository,
            DailyLogRepository dailyLogRepository,
            ExamRepository examRepository,
            ExamProtocolEngine examProtocolEngine,
            Clock clock
    ) {
        this.planRepository = planRepository;
        this.dailyLogRepository = dailyLogRepository;
        this.examRepository = examRepository;
        this.examProtocolEngine = examProtocolEngine;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public WeeklyReviewReport buildReview(Integer requestedWeekNumber) {
        StudentSettings settings = planRepository.getSettings();
        List<StudyWeek> allWeeks = planRepository.findAllWeeks();
        List<Phase> phases = planRepository.findAllPhases();
        List<GateItem> allGates = planRepository.findAllGateItems();
        List<DawExam> exams = examRepository.findAllOrderedByDate();

        LocalDate today = LocalDate.now(clock);
        StudyWeek selectedWeek = selectWeek(allWeeks, requestedWeekNumber, today);
        Phase phase = phases.stream()
                .filter(p -> p.id() == selectedWeek.phaseId())
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("Phase missing for week " + selectedWeek.weekNumber()));

        WeekBudgetResolution budget = examProtocolEngine.resolveWeek(selectedWeek, settings, exams);
        List<DailyLog> weekLogs = dailyLogRepository.findBetween(selectedWeek.startDate(), selectedWeek.endDate());
        BigDecimal loggedHours = weekLogs.stream()
                .map(DailyLog::hoursStudied)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal delta = loggedHours.subtract(budget.effectiveBudgetHours());

        int budgetPercent = budget.effectiveBudgetHours().compareTo(BigDecimal.ZERO) == 0
                ? 100
                : Math.round((loggedHours.floatValue() / budget.effectiveBudgetHours().floatValue()) * 100.0f);

        List<GateItem> phaseGates = allGates.stream()
                .filter(g -> g.phaseId() == phase.id())
                .toList();
        int completedPhaseGates = (int) phaseGates.stream().filter(GateItem::completed).count();
        boolean phaseGatePassed = phase.gateCompleted()
                || (!phaseGates.isEmpty() && completedPhaseGates == phaseGates.size());

        int completedCoreWeeks = (int) allWeeks.stream().filter(StudyWeek::completed).count();
        LocalDate benchmarkDate = today.isBefore(selectedWeek.endDate()) ? today : selectedWeek.endDate();
        int elapsedScheduledWeeks = (int) allWeeks.stream()
                .filter(w -> !w.endDate().isAfter(benchmarkDate))
                .count();
        int slippageWeeks = Math.max(0, elapsedScheduledWeeks - completedCoreWeeks);

        VerdictOutcome verdict = evaluateVerdict(
                selectedWeek,
                budget,
                loggedHours,
                slippageWeeks,
                settings.expectedSlippageWeeks(),
                allWeeks.get(0).startDate(),
                today
        );

        return new WeeklyReviewReport(
                selectedWeek,
                phase,
                budget,
                loggedHours,
                delta,
                budgetPercent,
                completedPhaseGates,
                phaseGates.size(),
                phaseGatePassed,
                completedCoreWeeks,
                elapsedScheduledWeeks,
                slippageWeeks,
                settings.expectedSlippageWeeks(),
                verdict.label(),
                verdict.onTrack(),
                verdict.guidance(),
                weekLogs,
                allWeeks
        );
    }

    @Transactional(readOnly = true)
    public ExamCalendarView loadExamCalendar() {
        StudentSettings settings = planRepository.getSettings();
        List<StudyWeek> weeks = planRepository.findAllWeeks();
        List<DawExam> exams = examRepository.findAllOrderedByDate();
        List<WeekBudgetResolution> impactedWeeks = examProtocolEngine.resolveAllWeeks(weeks, settings, exams).stream()
                .filter(r -> r.mode() == WeekMode.EXAM_PREP || r.mode() == WeekMode.BUFFER)
                .toList();
        return new ExamCalendarView(exams, impactedWeeks, settings);
    }

    @Transactional
    public void addExam(String subject, String title, LocalDate examDate, String notes) {
        examRepository.create(
                subject.trim(),
                title.trim(),
                examDate,
                notes == null ? "" : notes.trim()
        );
    }

    @Transactional
    public void updateExam(long id, String subject, String title, LocalDate examDate, String notes) {
        int rows = examRepository.update(
                id,
                subject.trim(),
                title.trim(),
                examDate,
                notes == null ? "" : notes.trim()
        );
        if (rows == 0) {
            throw new NoSuchElementException("DAW exam not found: " + id);
        }
    }

    @Transactional
    public void deleteExam(long id) {
        int rows = examRepository.delete(id);
        if (rows == 0) {
            throw new NoSuchElementException("DAW exam not found: " + id);
        }
    }

    private static StudyWeek selectWeek(List<StudyWeek> weeks, Integer requestedWeekNumber, LocalDate today) {
        if (weeks.isEmpty()) {
            throw new NoSuchElementException("No study weeks configured");
        }
        if (requestedWeekNumber != null) {
            return weeks.stream()
                    .filter(w -> w.weekNumber() == requestedWeekNumber)
                    .findFirst()
                    .orElseThrow(() -> new NoSuchElementException("Week not found: " + requestedWeekNumber));
        }
        for (StudyWeek week : weeks) {
            if (!today.isBefore(week.startDate()) && !today.isAfter(week.endDate())) {
                return week;
            }
        }
        if (today.isBefore(weeks.get(0).startDate())) {
            return weeks.get(0);
        }
        return weeks.get(weeks.size() - 1);
    }

    private static VerdictOutcome evaluateVerdict(
            StudyWeek week,
            WeekBudgetResolution budget,
            BigDecimal loggedHours,
            int slippageWeeks,
            int toleranceWeeks,
            LocalDate planStartDate,
            LocalDate today
    ) {
        if (today.isBefore(planStartDate) && slippageWeeks == 0 && budget.mode() != WeekMode.EXAM_PREP) {
            return new VerdictOutcome(
                    "ON TRACK · PLAN NOT STARTED YET",
                    true,
                    "Study plan begins on " + planStartDate + ". No weeks have elapsed yet — zero slippage."
            );
        }
        if (budget.mode() == WeekMode.EXAM_PREP && slippageWeeks <= toleranceWeeks) {
            return new VerdictOutcome(
                    "ON TRACK · EXAM PROTOCOL (2H REVIEW CAP)",
                    true,
                    "DAW exam is within 10 days. Keep study-plan work capped at "
                            + budget.effectiveBudgetHours() + "h of light review; DAW exams are Priority #1."
            );
        }
        if (budget.mode() == WeekMode.BUFFER && slippageWeeks <= toleranceWeeks) {
            return new VerdictOutcome(
                    "ON TRACK · POST-EXAM BUFFER",
                    true,
                    "Recovery buffer week active. Consolidate notes and pick one high-leverage gate item next."
            );
        }

        boolean weekFinished = today.isAfter(week.endDate());
        BigDecimal minHealthyHours = budget.effectiveBudgetHours().multiply(new BigDecimal("0.75"));
        boolean hoursHealthy = !weekFinished || loggedHours.compareTo(minHealthyHours) >= 0;

        if (slippageWeeks == 0 && hoursHealthy) {
            return new VerdictOutcome(
                    "ON TRACK",
                    true,
                    "Schedule and weekly hour target are aligned. Focus strictly on the current phase gate."
            );
        }

        if (slippageWeeks == 0) {
            return new VerdictOutcome(
                    "BEHIND WEEKLY HOURS TARGET (0W SCHEDULE SLIPPAGE)",
                    false,
                    "No week-level slippage yet, but logged hours fell below 75% of this week's target. "
                            + "Keep scope tight on the active phase gate without borrowing from DAW time."
            );
        }

        if (slippageWeeks <= toleranceWeeks) {
            return new VerdictOutcome(
                    "BEHIND (" + slippageWeeks + "W SLIPPAGE · WITHIN " + toleranceWeeks + "W BUFFER)",
                    false,
                    "Expected 3–4 week slippage rule applies: trim optional project features to hit the phase gate, "
                            + "pause side-track badges, and NEVER cut DAW exam or Spanish class hours."
            );
        }

        return new VerdictOutcome(
                "BEHIND (" + slippageWeeks + "W SLIPPAGE · EXCEEDS " + toleranceWeeks + "W BUFFER)",
                false,
                "Slippage exceeds the " + toleranceWeeks + "-week tolerance. Aggressively descope current project "
                        + "to the bare phase-gate checklist items while keeping DAW coursework untouchable."
        );
    }

    private record VerdictOutcome(String label, boolean onTrack, String guidance) {
    }

    public record ExamCalendarView(
            List<DawExam> exams,
            List<WeekBudgetResolution> impactedWeeks,
            StudentSettings settings
    ) {
    }
}
