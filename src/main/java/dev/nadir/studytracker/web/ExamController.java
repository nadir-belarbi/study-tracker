package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.WeeklyReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class ExamController {

    private final WeeklyReviewService weeklyReviewService;

    public ExamController(WeeklyReviewService weeklyReviewService) {
        this.weeklyReviewService = weeklyReviewService;
    }

    @GetMapping("/exams")
    public String showExams(Model model) {
        model.addAttribute("calendar", weeklyReviewService.loadExamCalendar());
        return "exams";
    }

    @PostMapping("/exams")
    public String addExam(
            @Valid @ModelAttribute ExamForm form,
            RedirectAttributes redirectAttributes
    ) {
        weeklyReviewService.addExam(form.subject(), form.title(), form.examDate(), form.notes());
        redirectAttributes.addFlashAttribute(
                "toastMessage",
                "Added DAW exam on " + form.examDate() + ". Automatic 10-day 2h cap and buffer week applied."
        );
        return "redirect:/exams";
    }

    @PostMapping("/exams/{id}")
    public String editExam(
            @PathVariable long id,
            @Valid @ModelAttribute ExamForm form,
            RedirectAttributes redirectAttributes
    ) {
        weeklyReviewService.updateExam(id, form.subject(), form.title(), form.examDate(), form.notes());
        redirectAttributes.addFlashAttribute("toastMessage", "Updated DAW exam date and recalculated budgets.");
        return "redirect:/exams";
    }

    @PostMapping("/exams/{id}/delete")
    public String deleteExam(
            @PathVariable long id,
            RedirectAttributes redirectAttributes
    ) {
        weeklyReviewService.deleteExam(id);
        redirectAttributes.addFlashAttribute("toastMessage", "Removed DAW exam.");
        return "redirect:/exams";
    }

    public record ExamForm(
            @NotBlank @Size(max = 120) String subject,
            @NotBlank @Size(max = 200) String title,
            @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate examDate,
            @Size(max = 500) String notes
    ) {
    }
}
