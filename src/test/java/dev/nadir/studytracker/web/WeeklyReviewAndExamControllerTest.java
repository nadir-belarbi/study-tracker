package dev.nadir.studytracker.web;

import dev.nadir.studytracker.domain.WeeklyReviewReport;
import dev.nadir.studytracker.service.DailyLogService;
import dev.nadir.studytracker.service.WeeklyReviewService;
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
        "spring.datasource.url=jdbc:h2:mem:m4review;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class WeeklyReviewAndExamControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WeeklyReviewService weeklyReviewService;

    @Autowired
    private DailyLogService dailyLogService;

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void managesDawExamsAndAppliesTwoHourCapAndBufferInWeeklyReview() throws Exception {
        mockMvc.perform(post("/exams")
                        .with(csrf())
                        .param("subject", "Bases de Datos")
                        .param("title", "2nd Evaluation SQL Exam")
                        .param("examDate", "2026-02-18")
                        .param("notes", "Joins and transactions"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/exams"));

        mockMvc.perform(get("/exams"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bases de Datos")))
                .andExpect(content().string(containsString("2026-02-08")))
                .andExpect(content().string(containsString("W7")))
                .andExpect(content().string(containsString("W8")));

        dailyLogService.recordLog(
                LocalDate.of(2026, 2, 16),
                new BigDecimal("1.50"),
                "Light SQL flashcard review",
                "",
                "Sit DAW BBDD exam"
        );

        WeeklyReviewReport prepReport = weeklyReviewService.buildReview(7);
        assertThat(prepReport.budget().effectiveBudgetHours()).isEqualByComparingTo(new BigDecimal("2.00"));
        assertThat(prepReport.loggedHours()).isEqualByComparingTo(new BigDecimal("1.50"));

        mockMvc.perform(get("/review").param("week", "7"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("2.00h")))
                .andExpect(content().string(containsString("Light SQL flashcard review")));

        mockMvc.perform(get("/review").param("week", "8"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Post-Exam Recovery Buffer")));

        long examId = weeklyReviewService.loadExamCalendar().exams().get(0).id();
        mockMvc.perform(post("/exams/" + examId)
                        .with(csrf())
                        .param("subject", "Bases de Datos")
                        .param("title", "Updated SQL Exam")
                        .param("examDate", "2026-02-19")
                        .param("notes", "Updated"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/exams"));

        mockMvc.perform(post("/exams/" + examId + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/exams"));

        assertThat(weeklyReviewService.loadExamCalendar().exams()).isEmpty();
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void reportsBehindSlippageGuidanceAndHandlesInvalidRequests() throws Exception {
        WeeklyReviewReport defaultReport = weeklyReviewService.buildReview(null);
        assertThat(defaultReport.slippageWeeks()).isGreaterThan(4);
        assertThat(defaultReport.onTrack()).isFalse();
        assertThat(defaultReport.verdictLabel()).contains("BEHIND");

        mockMvc.perform(get("/review").param("week", "999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/exams/999999/delete").with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/exams")
                        .with(csrf())
                        .param("subject", "")
                        .param("title", "")
                        .param("examDate", "2026-02-18"))
                .andExpect(status().isBadRequest());
    }
}
