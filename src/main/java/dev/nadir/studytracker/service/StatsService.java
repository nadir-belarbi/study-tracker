package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.DailyLog;
import dev.nadir.studytracker.domain.DawExam;
import dev.nadir.studytracker.domain.StreakSummary;
import dev.nadir.studytracker.domain.StudentSettings;
import dev.nadir.studytracker.domain.StudyWeek;
import dev.nadir.studytracker.domain.WeekBudgetResolution;
import dev.nadir.studytracker.repository.DailyLogRepository;
import dev.nadir.studytracker.repository.ExamRepository;
import dev.nadir.studytracker.repository.PlanRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatsService {

    private static final int COMMIT_WINDOW_DAYS = 28;
    private static final int HEATMAP_WEEKS = 28;

    private final PlanRepository planRepository;
    private final DailyLogRepository dailyLogRepository;
    private final ExamRepository examRepository;
    private final ExamProtocolEngine examProtocolEngine;
    private final StreakCalculator streakCalculator;
    private final GithubActivityClient githubActivityClient;
    private final Clock clock;

    public StatsService(
            PlanRepository planRepository,
            DailyLogRepository dailyLogRepository,
            ExamRepository examRepository,
            ExamProtocolEngine examProtocolEngine,
            StreakCalculator streakCalculator,
            GithubActivityClient githubActivityClient,
            Clock clock
    ) {
        this.planRepository = planRepository;
        this.dailyLogRepository = dailyLogRepository;
        this.examRepository = examRepository;
        this.examProtocolEngine = examProtocolEngine;
        this.streakCalculator = streakCalculator;
        this.githubActivityClient = githubActivityClient;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public StatsPageModel buildStats() {
        StudentSettings settings = planRepository.getSettings();
        List<StudyWeek> weeks = planRepository.findAllWeeks();
        List<DawExam> exams = examRepository.findAllOrderedByDate();
        List<DailyLog> allLogs = dailyLogRepository.findAllOrderByDateDesc();
        LocalDate today = LocalDate.now(clock);

        StreakSummary streak = streakCalculator.calculate(allLogs, today);
        List<WeeklyHoursBar> weeklyBars = buildWeeklyHoursChart(weeks, settings, exams, allLogs);
        List<HeatmapCell> heatmapCells = buildHeatmap(allLogs, today);
        GithubActivityClient.GithubCommitSnapshot commits =
                githubActivityClient.fetchRecentDailyCommits(settings.githubUsername(), COMMIT_WINDOW_DAYS);

        return new StatsPageModel(
                settings,
                streak,
                weeklyBars,
                heatmapCells,
                commits
        );
    }

    private List<WeeklyHoursBar> buildWeeklyHoursChart(
            List<StudyWeek> weeks,
            StudentSettings settings,
            List<DawExam> exams,
            List<DailyLog> allLogs
    ) {
        List<WeekBudgetResolution> budgets = examProtocolEngine.resolveAllWeeks(weeks, settings, exams);
        List<BigDecimal> loggedPerWeek = new ArrayList<>(weeks.size());
        float maxHours = 16.0f;
        for (int i = 0; i < weeks.size(); i++) {
            StudyWeek week = weeks.get(i);
            WeekBudgetResolution budget = budgets.get(i);
            BigDecimal logged = sumHoursBetween(allLogs, week.startDate(), week.endDate());
            loggedPerWeek.add(logged);
            if (budget.effectiveBudgetHours().floatValue() > maxHours) {
                maxHours = budget.effectiveBudgetHours().floatValue();
            }
            if (logged.floatValue() > maxHours) {
                maxHours = logged.floatValue();
            }
        }

        List<WeeklyHoursBar> bars = new ArrayList<>(weeks.size());
        for (int i = 0; i < weeks.size(); i++) {
            StudyWeek week = weeks.get(i);
            WeekBudgetResolution budget = budgets.get(i);
            BigDecimal logged = loggedPerWeek.get(i);

            int x = 30 + (i * 19);
            int budgetHeight = Math.max(3, Math.round((budget.effectiveBudgetHours().floatValue() / maxHours) * 120.0f));
            int actualHeight = logged.compareTo(BigDecimal.ZERO) == 0
                    ? 0
                    : Math.max(3, Math.round((logged.floatValue() / maxHours) * 120.0f));

            bars.add(new WeeklyHoursBar(
                    week.weekNumber(),
                    logged,
                    budget.effectiveBudgetHours(),
                    budget.mode().getLabel(),
                    x,
                    140 - budgetHeight,
                    budgetHeight,
                    140 - actualHeight,
                    actualHeight,
                    (week.weekNumber() == 1 || week.weekNumber() % 5 == 0)
            ));
        }
        return bars;
    }

    private static BigDecimal sumHoursBetween(List<DailyLog> logs, LocalDate start, LocalDate end) {
        BigDecimal sum = BigDecimal.ZERO;
        for (DailyLog log : logs) {
            if (!log.logDate().isBefore(start) && !log.logDate().isAfter(end)) {
                sum = sum.add(log.hoursStudied());
            }
        }
        return sum;
    }

    private static List<HeatmapCell> buildHeatmap(List<DailyLog> allLogs, LocalDate today) {
        Map<LocalDate, BigDecimal> hoursByDate = new HashMap<>();
        for (DailyLog log : allLogs) {
            hoursByDate.merge(log.logDate(), log.hoursStudied(), BigDecimal::add);
        }

        LocalDate endSunday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));
        LocalDate startSunday = endSunday.minusDays((HEATMAP_WEEKS * 7L) - 1L);

        List<HeatmapCell> cells = new ArrayList<>(HEATMAP_WEEKS * 7);
        for (int col = 0; col < HEATMAP_WEEKS; col++) {
            for (int row = 0; row < 7; row++) {
                LocalDate cellDate = startSunday.plusDays((col * 7L) + row);
                BigDecimal hours = hoursByDate.getOrDefault(cellDate, BigDecimal.ZERO);
                cells.add(new HeatmapCell(
                        cellDate,
                        hours,
                        28 + (col * 16),
                        14 + (row * 16),
                        classifyHeatLevel(hours)
                ));
            }
        }
        return cells;
    }

    private static String classifyHeatLevel(BigDecimal hours) {
        float h = hours.floatValue();
        if (h <= 0.0f) {
            return "heat-0";
        }
        if (h < 1.0f) {
            return "heat-1";
        }
        if (h < 2.0f) {
            return "heat-2";
        }
        if (h < 3.5f) {
            return "heat-3";
        }
        return "heat-4";
    }

    public record WeeklyHoursBar(
            int weekNumber,
            BigDecimal loggedHours,
            BigDecimal budgetHours,
            String modeLabel,
            int x,
            int budgetY,
            int budgetHeight,
            int actualY,
            int actualHeight,
            boolean showAxisLabel
    ) {
    }

    public record HeatmapCell(
            LocalDate date,
            BigDecimal hours,
            int x,
            int y,
            String cssClass
    ) {
    }

    public record StatsPageModel(
            StudentSettings settings,
            StreakSummary streak,
            List<WeeklyHoursBar> weeklyBars,
            List<HeatmapCell> heatmapCells,
            GithubActivityClient.GithubCommitSnapshot githubCommits
    ) {
    }
}
