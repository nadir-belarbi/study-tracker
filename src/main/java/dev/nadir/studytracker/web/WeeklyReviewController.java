package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.WeeklyReviewService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class WeeklyReviewController {

    private final WeeklyReviewService weeklyReviewService;

    public WeeklyReviewController(WeeklyReviewService weeklyReviewService) {
        this.weeklyReviewService = weeklyReviewService;
    }

    @GetMapping("/review")
    public String showReview(
            @RequestParam(name = "week", required = false) Integer week,
            Model model
    ) {
        model.addAttribute("report", weeklyReviewService.buildReview(week));
        return "review";
    }
}
