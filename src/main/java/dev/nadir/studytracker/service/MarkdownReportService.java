package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.DailyLog;
import dev.nadir.studytracker.domain.GateItem;
import dev.nadir.studytracker.domain.ResourceStatus;
import dev.nadir.studytracker.domain.StreakSummary;
import dev.nadir.studytracker.domain.StudyWeek;
import dev.nadir.studytracker.domain.WeeklyReviewReport;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MarkdownReportService {

    private final WeeklyReviewService weeklyReviewService;
    private final DailyLogService dailyLogService;
    private final GateService gateService;
    private final ResourceService resourceService;
    private final Clock clock;

    public MarkdownReportService(
            WeeklyReviewService weeklyReviewService,
            DailyLogService dailyLogService,
            GateService gateService,
            ResourceService resourceService,
            Clock clock
    ) {
        this.weeklyReviewService = weeklyReviewService;
        this.dailyLogService = dailyLogService;
        this.gateService = gateService;
        this.resourceService = resourceService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ExportBundle generateWeeklyReport(Integer requestedWeek) {
        WeeklyReviewReport review = weeklyReviewService.buildReview(requestedWeek);
        StreakSummary streak = dailyLogService.loadDashboard().streak();
        GateService.PhaseGateSection activeGateSection = gateService.loadGateSections().stream()
                .filter(s -> s.phase().id() == review.phase().id())
                .findFirst()
                .orElse(null);
        List<ResourceService.ResourceRow> activeResources = resourceService.loadBoard(null, null).rows().stream()
                .filter(r -> r.item().status() != ResourceStatus.TODO)
                .toList();

        String markdown = renderMarkdown(review, streak, activeGateSection, activeResources, LocalDate.now(clock));
        return new ExportBundle(
                review.selectedWeek().weekNumber(),
                review.allWeeks(),
                markdown
        );
    }

    private static String renderMarkdown(
            WeeklyReviewReport review,
            StreakSummary streak,
            GateService.PhaseGateSection gateSection,
            List<ResourceService.ResourceRow> activeResources,
            LocalDate generatedOn
    ) {
        StudyWeek week = review.selectedWeek();
        StringBuilder md = new StringBuilder(2048);

        md.append("# Weekly Study Report — Week ")
                .append(week.weekNumber())
                .append(" (")
                .append(week.startDate())
                .append(" → ")
                .append(week.endDate())
                .append(")\n\n");

        md.append("> Generated on `").append(generatedOn).append("` · Phase: **")
                .append(review.phase().title()).append("**\n\n");

        md.append("## Summary Metrics\n\n");
        md.append("| Metric | Value |\n");
        md.append("| :--- | :--- |\n");
        md.append("| **Verdict** | `").append(review.verdictLabel()).append("` |\n");
        md.append("| **Capacity Mode** | ").append(review.budget().mode().getLabel()).append(" |\n");
        md.append("| **Hours vs Budget** | ")
                .append(review.loggedHours()).append("h / ")
                .append(review.budget().effectiveBudgetHours()).append("h (")
                .append(review.budgetPercent()).append("%) |\n");
        md.append("| **Streak** | ")
                .append(streak.currentStreakDays()).append("d current (best: ")
                .append(streak.longestStreakDays()).append("d, total logged: ")
                .append(streak.totalHoursLogged()).append("h) |\n");
        md.append("| **Phase Gate** | ")
                .append(review.completedPhaseGates()).append("/")
                .append(review.totalPhaseGates())
                .append(review.phaseGatePassed() ? " (PASSED)" : " (IN PROGRESS)")
                .append(" |\n");
        md.append("| **Schedule Slippage** | ")
                .append(review.slippageWeeks()).append(" weeks (tolerance: ")
                .append(review.expectedSlippageToleranceWeeks()).append(" weeks) |\n");
        md.append("| **Week Target** | ").append(escapePipes(week.deliverableTarget())).append(" |\n\n");

        md.append("**Guidance:** ").append(review.recoveryGuidance()).append("\n\n");

        appendLogsSection(md, review.weekLogs());
        appendGateSection(md, review, gateSection);
        appendResourceSection(md, activeResources);

        return md.toString();
    }

    private static void appendLogsSection(StringBuilder md, List<DailyLog> logs) {
        md.append("## What Shipped This Week\n\n");
        if (logs.isEmpty()) {
            md.append("- _No daily study sessions recorded in this 7-day window yet._\n\n");
            md.append("## Blockers\n\n- None logged.\n\n");
            md.append("## Next Steps\n\n- Execute current week deliverable target.\n\n");
            return;
        }
        for (DailyLog log : logs) {
            md.append("- **").append(log.logDate()).append("** (`")
                    .append(log.hoursStudied()).append("h`): ")
                    .append(log.shipped()).append("\n");
        }
        md.append("\n## Blockers\n\n");
        boolean anyBlocker = false;
        for (DailyLog log : logs) {
            if (!log.blockers().isBlank()) {
                anyBlocker = true;
                md.append("- **").append(log.logDate()).append("**: ").append(log.blockers()).append("\n");
            }
        }
        if (!anyBlocker) {
            md.append("- None reported.\n");
        }
        md.append("\n## Next Steps\n\n");
        DailyLog latest = logs.get(logs.size() - 1);
        md.append("- ").append(latest.nextStep()).append("\n\n");
    }

    private static void appendGateSection(
            StringBuilder md,
            WeeklyReviewReport review,
            GateService.PhaseGateSection gateSection
    ) {
        md.append("## Active Phase Gate Checklist — ").append(review.phase().title()).append("\n\n");
        if (gateSection != null) {
            for (GateItem item : gateSection.items()) {
                md.append("- [").append(item.completed() ? "x" : " ").append("] ")
                        .append(item.label()).append("\n");
            }
        }
        if (review.phase().repoUrl() != null) {
            md.append("- Repository: ").append(review.phase().repoUrl()).append("\n");
        }
        if (review.phase().liveUrl() != null) {
            md.append("- Live URL: ").append(review.phase().liveUrl()).append("\n");
        }
        if (review.phase().writeupUrl() != null) {
            md.append("- Write-Up: ").append(review.phase().writeupUrl()).append("\n");
        }
        md.append("\n");
    }

    private static void appendResourceSection(StringBuilder md, List<ResourceService.ResourceRow> activeResources) {
        md.append("## Active & Completed Study Resources\n\n");
        if (activeResources.isEmpty()) {
            md.append("- _All seeded resources are currently queued in TODO._\n");
            return;
        }
        for (ResourceService.ResourceRow row : activeResources) {
            md.append("- [").append(row.item().status()).append("] **")
                    .append(row.item().title()).append("** (`")
                    .append(row.item().hoursSpent()).append("h`)");
            if (!row.item().notes().isBlank()) {
                md.append(" — ").append(row.item().notes());
            }
            md.append("\n");
        }
    }

    private static String escapePipes(String text) {
        return text.replace("|", "\\|");
    }

    public record ExportBundle(
            int selectedWeekNumber,
            List<StudyWeek> allWeeks,
            String markdown
    ) {
    }
}
