package dev.nadir.studytracker.web;

import dev.nadir.studytracker.domain.DailyLog;
import dev.nadir.studytracker.repository.DailyLogRepository;
import dev.nadir.studytracker.service.DailyLogService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:m3logs;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class DailyLogServiceAndControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DailyLogService dailyLogService;

    @Autowired
    private DailyLogRepository dailyLogRepository;

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void recordsUpsertsEditsAndDeletesDailyLogsLinkedToStudyWeeks() throws Exception {
        mockMvc.perform(post("/logs")
                        .with(csrf())
                        .param("logDate", "2026-01-05")
                        .param("hoursStudied", "1.75")
                        .param("shipped", "Solved 5 Exercism Java exercises")
                        .param("blockers", "")
                        .param("nextStep", "Start Bandit level 6"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/logs"));

        mockMvc.perform(post("/logs")
                        .with(csrf())
                        .param("logDate", "2026-01-05")
                        .param("hoursStudied", "2.25")
                        .param("shipped", "Solved 7 Exercism Java exercises")
                        .param("blockers", "None")
                        .param("nextStep", "Start Bandit level 8"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/logs"));

        List<DailyLog> rangeLogs = dailyLogRepository.findBetween(
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 10)
        );
        assertThat(rangeLogs).hasSize(1);
        DailyLog saved = rangeLogs.get(0);
        assertThat(saved.weekNumber()).isEqualTo(1);
        assertThat(saved.hoursStudied()).isEqualByComparingTo(new BigDecimal("2.25"));

        mockMvc.perform(get("/logs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Solved 7 Exercism Java exercises")))
                .andExpect(content().string(containsString("W1")));

        mockMvc.perform(post("/logs/" + saved.id())
                        .with(csrf())
                        .param("logDate", "2026-01-06")
                        .param("hoursStudied", "1.50")
                        .param("shipped", "Completed Bandit levels 8-12")
                        .param("blockers", "SSH key permissions quirk")
                        .param("nextStep", "Read Pro Git ch 2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/logs"));

        assertThat(dailyLogService.loadDashboard().logs().get(0).logDate())
                .isEqualTo(LocalDate.of(2026, 1, 6));

        mockMvc.perform(post("/logs/" + saved.id() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/logs"));

        assertThat(dailyLogService.loadDashboard().logs()).isEmpty();
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void validatesInputBoundsAndHandlesMissingLogIds() throws Exception {
        mockMvc.perform(post("/logs")
                        .with(csrf())
                        .param("logDate", "2026-01-05")
                        .param("hoursStudied", "16.25")
                        .param("shipped", "Too many hours")
                        .param("nextStep", "Next"))
                .andExpect(status().isBadRequest());

        dailyLogService.recordLog(LocalDate.of(2026, 1, 7), new BigDecimal("2.00"), "Day A", "", "Next A");
        dailyLogService.recordLog(LocalDate.of(2026, 1, 8), new BigDecimal("2.00"), "Day B", "", "Next B");
        long dayBId = dailyLogRepository.findByDate(LocalDate.of(2026, 1, 8)).orElseThrow().id();

        mockMvc.perform(post("/logs/" + dayBId)
                        .with(csrf())
                        .param("logDate", "2026-01-07")
                        .param("hoursStudied", "2.00")
                        .param("shipped", "Collision attempt")
                        .param("nextStep", "Next"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/logs/999999/delete").with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/logs/999999")
                        .with(csrf())
                        .param("logDate", "2026-01-05")
                        .param("hoursStudied", "1.0")
                        .param("shipped", "Valid")
                        .param("nextStep", "Valid"))
                .andExpect(status().isNotFound());
    }
}
