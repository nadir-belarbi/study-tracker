package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.PlanService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    @GetMapping("/plan")
    public String showPlan(Model model) {
        model.addAttribute("overview", planService.loadOverview());
        return "plan";
    }

    @PostMapping("/plan/settings")
    public String updateSettings(
            @Valid @ModelAttribute SettingsForm form,
            RedirectAttributes redirectAttributes
    ) {
        planService.updateSettings(
                form.studentName(),
                form.careerGoal(),
                form.termWeeklyHours(),
                form.summerWeeklyHours(),
                form.examPrepWeeklyHours(),
                form.expectedSlippageWeeks(),
                form.githubUsername()
        );
        redirectAttributes.addFlashAttribute("toastMessage", "Updated capacity budgets and student profile.");
        return "redirect:/plan";
    }

    @PostMapping("/plan/phases/{phaseId}")
    public String updatePhase(
            @PathVariable long phaseId,
            @Valid @ModelAttribute PhaseForm form,
            RedirectAttributes redirectAttributes
    ) {
        planService.updatePhase(
                phaseId,
                form.title(),
                form.dateRangeLabel(),
                form.focusSummary(),
                form.gateDescription()
        );
        redirectAttributes.addFlashAttribute("toastMessage", "Saved phase details.");
        return "redirect:/plan#phase-" + phaseId;
    }

    @PostMapping("/plan/weeks/{weekId}")
    public String updateWeek(
            @PathVariable long weekId,
            @Valid @ModelAttribute WeekForm form,
            Model model,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes
    ) {
        try {
            planService.updateWeek(
                    weekId,
                    form.startDate(),
                    form.endDate(),
                    form.focusTopics(),
                    form.deliverableTarget(),
                    Boolean.TRUE.equals(form.completed())
            );
        } catch (IllegalArgumentException ex) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("overview", planService.loadOverview());
            model.addAttribute("errorMessage", ex.getMessage());
            return "plan";
        }
        redirectAttributes.addFlashAttribute("toastMessage", "Updated week plan.");
        return "redirect:/plan";
    }

    @PostMapping("/plan/weeks/{weekId}/toggle")
    public String toggleWeek(
            @PathVariable long weekId,
            RedirectAttributes redirectAttributes
    ) {
        planService.toggleWeekCompleted(weekId);
        redirectAttributes.addFlashAttribute("toastMessage", "Toggled week completion status.");
        return "redirect:/plan";
    }

    public record SettingsForm(
            @NotBlank @Size(max = 120) String studentName,
            @NotBlank @Size(max = 255) String careerGoal,
            @NotNull @DecimalMin("1.0") @DecimalMax("60.0") BigDecimal termWeeklyHours,
            @NotNull @DecimalMin("1.0") @DecimalMax("80.0") BigDecimal summerWeeklyHours,
            @NotNull @DecimalMin("0.0") @DecimalMax("20.0") BigDecimal examPrepWeeklyHours,
            @Min(0) @Max(16) int expectedSlippageWeeks,
            @NotBlank @Size(max = 100) @Pattern(regexp = "^[A-Za-z0-9-]+$") String githubUsername
    ) {
    }

    public record PhaseForm(
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 80) String dateRangeLabel,
            @NotBlank @Size(max = 400) String focusSummary,
            @NotBlank @Size(max = 500) String gateDescription
    ) {
    }

    public record WeekForm(
            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @NotBlank @Size(max = 400) String focusTopics,
            @NotBlank @Size(max = 400) String deliverableTarget,
            Boolean completed
    ) {
    }
}
