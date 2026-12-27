package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.StatsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class StatsController {

    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/stats")
    public String showStats(Model model) {
        model.addAttribute("stats", statsService.buildStats());
        return "stats";
    }
}
