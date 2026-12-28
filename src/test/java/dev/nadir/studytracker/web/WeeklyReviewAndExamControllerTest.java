package dev.nadir.studytracker.web;

import dev.nadir.studytracker.domain.StudyWeek;
import dev.nadir.studytracker.domain.WeeklyReviewReport;
import dev.nadir.studytracker.repository.DailyLogRepository;
import dev.nadir.studytracker.repository.ExamRepository;
import dev.nadir.studytracker.repository.PlanRepository;
import dev.nadir.studytracker.service.DailyLogService;
import dev.nadir.studytracker.service.ExamProtocolEngine;
import dev.nadir.studytracker.service.PlanService;
import dev.nadir.studytracker.service.WeeklyReviewService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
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
        "spring.datasource.url=jdbc:h2:mem:m4review;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class WeeklyReviewAndExamControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WeeklyReviewService weeklyReviewService;

    @Autowired
    private DailyLogService dailyLogService;

    @Autowired
    private PlanService planService;

    @Autowired
    private PlanRepository planRepository;

    @Autowired
    private DailyLogRepository dailyLogRepository;

    @Autowired
    private ExamRepository examRepository;

    @Autowired
    private ExamProtocolEngine examProtocolEngine;

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void managesDawExamsAndAppliesTwoHourCapAndBufferInWeeklyReview() throws Exception {
        mockMvc.perform(post("/exams")
                        .with(csrf())
                        .param("subject", "Bases de Datos")
                        .param("title", "2nd Evaluation SQL Exam")
                        .param("examDate", "2027-02-18")
                        .param("notes", "Joins and transactions"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/exams"));

        mockMvc.perform(get("/exams"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bases de Datos")))
                .andExpect(content().string(containsString("2027-02-08")))
                .andExpect(content().string(containsString("W7")))
                .andExpect(content().string(containsString("W8")));

        dailyLogService.recordLog(
                LocalDate.of(2027, 2, 16),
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
                        .param("examDate", "2027-02-19")
                        .param("notes", "Updated"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/exams"));

        mockMvc.perform(post("/exams/" + examId + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/exams"));

        assertThat(weeklyReviewService.loadExamCalendar().exams()).isEmpty();
    }

    @Test
    void computesBehindAndOnTrackCorrectlyBeforeDuringAndAfterPlan() {
        List<StudyWeek> weeks = planRepository.findAllWeeks();

        // 1. Before the 2027 plan starts (2026-12-28)
        WeeklyReviewReport beforePlan = reviewAt(LocalDate.of(2026, 12, 28)).buildReview(null);
        assertThat(beforePlan.selectedWeek().weekNumber()).isEqualTo(1);
        assertThat(beforePlan.elapsedScheduledWeeks()).isZero();
        assertThat(beforePlan.slippageWeeks()).isZero();
        assertThat(beforePlan.onTrack()).isTrue();
        assertThat(beforePlan.verdictLabel()).contains("ON TRACK").contains("NOT STARTED");

        // 2. During the plan (2027-01-20, inside Week 3; Weeks 1 & 2 elapsed)
        WeeklyReviewReport duringBehind = reviewAt(LocalDate.of(2027, 1, 20)).buildReview(null);
        assertThat(duringBehind.selectedWeek().weekNumber()).isEqualTo(3);
        assertThat(duringBehind.elapsedScheduledWeeks()).isEqualTo(2);
        assertThat(duringBehind.slippageWeeks()).isEqualTo(2);
        assertThat(duringBehind.onTrack()).isFalse();
        assertThat(duringBehind.verdictLabel()).contains("BEHIND");

        planService.toggleWeekCompleted(weeks.get(0).id());
        planService.toggleWeekCompleted(weeks.get(1).id());

        WeeklyReviewReport duringOnTrack = reviewAt(LocalDate.of(2027, 1, 20)).buildReview(null);
        assertThat(duringOnTrack.selectedWeek().weekNumber()).isEqualTo(3);
        assertThat(duringOnTrack.elapsedScheduledWeeks()).isEqualTo(2);
        assertThat(duringOnTrack.slippageWeeks()).isZero();
        assertThat(duringOnTrack.onTrack()).isTrue();
        assertThat(duringOnTrack.verdictLabel()).contains("ON TRACK");

        // 3. After the plan ends (2027-10-20; all 40 weeks elapsed)
        WeeklyReviewReport afterBehind = reviewAt(LocalDate.of(2027, 10, 20)).buildReview(null);
        assertThat(afterBehind.selectedWeek().weekNumber()).isEqualTo(40);
        assertThat(afterBehind.elapsedScheduledWeeks()).isEqualTo(40);
        assertThat(afterBehind.slippageWeeks()).isEqualTo(38);
        assertThat(afterBehind.onTrack()).isFalse();
        assertThat(afterBehind.verdictLabel()).contains("BEHIND");

        for (int i = 2; i < weeks.size(); i++) {
            planService.toggleWeekCompleted(weeks.get(i).id());
        }
        dailyLogService.recordLog(
                LocalDate.of(2027, 10, 6),
                new BigDecimal("6.50"),
                "Sent final outreach batch",
                "",
                "Follow up on interviews"
        );

        WeeklyReviewReport afterOnTrack = reviewAt(LocalDate.of(2027, 10, 20)).buildReview(null);
        assertThat(afterOnTrack.selectedWeek().weekNumber()).isEqualTo(40);
        assertThat(afterOnTrack.elapsedScheduledWeeks()).isEqualTo(40);
        assertThat(afterOnTrack.slippageWeeks()).isZero();
        assertThat(afterOnTrack.onTrack()).isTrue();
        assertThat(afterOnTrack.verdictLabel()).contains("ON TRACK");
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void handlesInvalidReviewAndExamRequests() throws Exception {
        mockMvc.perform(get("/review").param("week", "999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/exams/999999/delete").with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/exams")
                        .with(csrf())
                        .param("subject", "")
                        .param("title", "")
                        .param("examDate", "2027-02-18"))
                .andExpect(status().isBadRequest());
    }

    private WeeklyReviewService reviewAt(LocalDate date) {
        Clock fixed = Clock.fixed(date.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        return new WeeklyReviewService(planRepository, dailyLogRepository, examRepository, examProtocolEngine, fixed);
    }
}
