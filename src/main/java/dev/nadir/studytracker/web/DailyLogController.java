package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.DailyLogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DailyLogController {

    private final DailyLogService dailyLogService;

    public DailyLogController(DailyLogService dailyLogService) {
        this.dailyLogService = dailyLogService;
    }

    @GetMapping("/logs")
    public String showLogs(Model model) {
        model.addAttribute("dashboard", dailyLogService.loadDashboard());
        return "logs";
    }

    @PostMapping("/logs")
    public String saveLog(
            @Valid @ModelAttribute DailyLogForm form,
            RedirectAttributes redirectAttributes
    ) {
        dailyLogService.recordLog(
                form.logDate(),
                form.hoursStudied(),
                form.shipped(),
                form.blockers(),
                form.nextStep()
        );
        redirectAttributes.addFlashAttribute("toastMessage", "Saved daily study log for " + form.logDate() + ".");
        return "redirect:/logs";
    }

    @PostMapping("/logs/{id}")
    public String editLog(
            @PathVariable long id,
            @Valid @ModelAttribute DailyLogForm form,
            RedirectAttributes redirectAttributes
    ) {
        dailyLogService.updateLog(
                id,
                form.logDate(),
                form.hoursStudied(),
                form.shipped(),
                form.blockers(),
                form.nextStep()
        );
        redirectAttributes.addFlashAttribute("toastMessage", "Updated log entry.");
        return "redirect:/logs";
    }

    @PostMapping("/logs/{id}/delete")
    public String deleteLog(
            @PathVariable long id,
            RedirectAttributes redirectAttributes
    ) {
        dailyLogService.deleteLog(id);
        redirectAttributes.addFlashAttribute("toastMessage", "Deleted log entry.");
        return "redirect:/logs";
    }

    public record DailyLogForm(
            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate logDate,
            @NotNull @DecimalMin("0.0") @DecimalMax("24.0") BigDecimal hoursStudied,
            @NotBlank @Size(max = 600) String shipped,
            @Size(max = 600) String blockers,
            @NotBlank @Size(max = 600) String nextStep
    ) {
    }
}
