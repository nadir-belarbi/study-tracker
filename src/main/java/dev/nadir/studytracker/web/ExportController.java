package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.BackupService;
import dev.nadir.studytracker.service.MarkdownReportService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ExportController {

    private static final MediaType MARKDOWN_MEDIA_TYPE =
            new MediaType("text", "markdown", StandardCharsets.UTF_8);

    private final MarkdownReportService markdownReportService;
    private final BackupService backupService;

    public ExportController(MarkdownReportService markdownReportService, BackupService backupService) {
        this.markdownReportService = markdownReportService;
        this.backupService = backupService;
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

    @GetMapping("/export/backup.json")
    public ResponseEntity<byte[]> downloadBackupJson() {
        byte[] json = backupService.exportJson();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setContentDisposition(
                ContentDisposition.attachment().filename("study-tracker-backup.json").build()
        );
        return ResponseEntity.ok()
                .headers(headers)
                .body(json);
    }

    @PostMapping("/export/restore")
    public String restoreBackupJson(
            @RequestParam("file") MultipartFile file,
            @RequestParam(name = "confirmReplace", defaultValue = "false") boolean confirmReplace,
            Model model,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes
    ) {
        try {
            if (!confirmReplace) {
                throw new IllegalArgumentException(
                        "Please confirm that restoring will replace current logs, exams, and gate status."
                );
            }
            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException("Please select a non-empty JSON backup file.");
            }
            if (file.getSize() > BackupService.MAX_BACKUP_BYTES) {
                throw new IllegalArgumentException("Backup file exceeds the 1 MiB size limit.");
            }
            BackupService.RestoreSummary summary = backupService.restoreJson(file.getBytes());
            redirectAttributes.addFlashAttribute(
                    "toastMessage",
                    "Saved pre-restore backup (" + summary.safetyBackupFilename() + ") and restored "
                            + summary.logsRestored() + " logs, "
                            + summary.examsRestored() + " exams, and "
                            + summary.gatesRestored() + " gates ("
                            + summary.gateItemsRestored() + " checklist items)."
            );
            return "redirect:/export";
        } catch (IllegalArgumentException | IOException ex) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("bundle", markdownReportService.generateWeeklyReport(null));
            model.addAttribute("errorMessage", ex instanceof IOException
                    ? "Could not read the uploaded backup file."
                    : ex.getMessage());
            return "export";
        }
    }
}
