package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.DailyLogService;
import dev.nadir.studytracker.service.StatsService;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:m6stats;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.mode.live-default=false"
})
class StatsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DailyLogService dailyLogService;

    @Autowired
    private StatsService statsService;

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void rendersWeeklyHoursChartConsistencyHeatmapAndCommitSeries() throws Exception {
        LocalDate today = LocalDate.now();
        dailyLogService.recordLog(today, new BigDecimal("4.00"), "Shipped SVG heatmap", "", "Export Markdown");
        dailyLogService.recordLog(today.minusDays(1), new BigDecimal("2.50"), "Shipped GitHub client", "", "Write tests");
        dailyLogService.recordLog(today.minusDays(2), new BigDecimal("1.25"), "Reviewed OWASP CSP", "", "Build SVG");
        dailyLogService.recordLog(today.minusDays(3), new BigDecimal("0.50"), "Quick flashcard drill", "", "Continue");

        dailyLogService.recordLog(LocalDate.of(2027, 3, 23), new BigDecimal("6.00"), "Intense W12 sprint 1", "", "Next");
        dailyLogService.recordLog(LocalDate.of(2027, 3, 24), new BigDecimal("6.00"), "Intense W12 sprint 2", "", "Next");
        dailyLogService.recordLog(LocalDate.of(2027, 3, 25), new BigDecimal("8.00"), "Intense W12 sprint 3", "", "Next");

        StatsService.StatsPageModel model = statsService.buildStats();
        assertThat(model.weeklyBars()).hasSize(40);
        assertThat(model.weeklyBars().get(0).budgetHeight())
                .isEqualTo(model.weeklyBars().get(14).budgetHeight());
        assertThat(model.heatmapCells()).hasSize(196);
        assertThat(model.githubCommits().dailyBars()).hasSize(28);

        mockMvc.perform(get("/stats"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hours per Week vs Effective Budget")))
                .andExpect(content().string(containsString("28-Week Study Consistency Heatmap")))
                .andExpect(content().string(containsString("Public GitHub Commits per Day")))
                .andExpect(content().string(containsString("heat-4")));
    }
}
