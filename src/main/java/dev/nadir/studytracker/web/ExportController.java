package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.MarkdownReportService;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ExportController {

    private static final MediaType MARKDOWN_MEDIA_TYPE =
            new MediaType("text", "markdown", StandardCharsets.UTF_8);

    private final MarkdownReportService markdownReportService;

    public ExportController(MarkdownReportService markdownReportService) {
        this.markdownReportService = markdownReportService;
    }

    @GetMapping("/export")
    public String showExport(
            @RequestParam(name = "week", required = false) Integer week,
            Model model
    ) {
        model.addAttribute("bundle", markdownReportService.generateWeeklyReport(week));
        return "export";
    }

    @GetMapping("/export/weekly.md")
    public ResponseEntity<byte[]> downloadMarkdown(
            @RequestParam(name = "week", required = false) Integer week
    ) {
        MarkdownReportService.ExportBundle bundle = markdownReportService.generateWeeklyReport(week);
        String filename = "weekly-report-w" + bundle.selectedWeekNumber() + ".md";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MARKDOWN_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok()
                .headers(headers)
                .body(bundle.markdown().getBytes(StandardCharsets.UTF_8));
    }
}
