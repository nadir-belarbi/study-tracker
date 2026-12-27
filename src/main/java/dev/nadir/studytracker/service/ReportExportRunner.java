package dev.nadir.studytracker.service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class ReportExportRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ReportExportRunner.class);
    private static final String EXPORT_OUTPUT_OPTION = "export.output";
    private static final String EXPORT_WEEK_OPTION = "export.week";

    private final MarkdownReportService markdownReportService;

    public ReportExportRunner(MarkdownReportService markdownReportService) {
        this.markdownReportService = markdownReportService;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!args.containsOption(EXPORT_OUTPUT_OPTION)) {
            return;
        }
        List<String> values = args.getOptionValues(EXPORT_OUTPUT_OPTION);
        if (values == null || values.isEmpty() || values.get(0).isBlank()) {
            throw new IllegalArgumentException("--export.output requires a target file path");
        }

        Integer requestedWeek = null;
        if (args.containsOption(EXPORT_WEEK_OPTION)) {
            List<String> weekVals = args.getOptionValues(EXPORT_WEEK_OPTION);
            if (weekVals != null && !weekVals.isEmpty() && !weekVals.get(0).isBlank()) {
                requestedWeek = Integer.valueOf(weekVals.get(0).trim());
            }
        }

        Path target = Path.of(values.get(0).trim()).toAbsolutePath().normalize();
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        MarkdownReportService.ExportBundle bundle = markdownReportService.generateWeeklyReport(requestedWeek);
        Files.writeString(target, bundle.markdown(), StandardCharsets.UTF_8);
        LOG.info("Exported weekly Markdown report (Week {}) to {}", bundle.selectedWeekNumber(), target);
    }
}
