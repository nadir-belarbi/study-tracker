package dev.nadir.studytracker.web;

import dev.nadir.studytracker.domain.PlanOverview;
import dev.nadir.studytracker.service.PlanService;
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
        "spring.datasource.url=jdbc:h2:mem:m2plan;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class PlanServiceAndControllerTest {

    @Autowired
    private PlanService planService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void loadsSeededFortyWeekCurriculumAndOptionalSideTrack() {
        PlanOverview overview = planService.loadOverview();

        assertThat(overview.corePhases()).hasSize(6);
        assertThat(overview.sideTrackPhases()).hasSize(1);
        assertThat(overview.totalCoreWeeks()).isEqualTo(40);
        assertThat(overview.totalCoreGates()).isEqualTo(6);
        assertThat(overview.totalCoreResources()).isEqualTo(15);
        assertThat(overview.settings().termWeeklyHours()).isEqualByComparingTo(new BigDecimal("8.00"));
        assertThat(overview.settings().summerWeeklyHours()).isEqualByComparingTo(new BigDecimal("13.50"));
        assertThat(overview.settings().planStartDate()).isEqualTo(LocalDate.of(2027, 1, 4));
        assertThat(overview.settings().summerStartDate()).isEqualTo(LocalDate.of(2027, 6, 7));
        assertThat(overview.settings().summerEndDate()).isEqualTo(LocalDate.of(2027, 9, 12));
        assertThat(overview.corePhases().get(0).weeks().get(0).startDate()).isEqualTo(LocalDate.of(2027, 1, 4));
        assertThat(overview.corePhases().get(0).weeks().get(0).endDate()).isEqualTo(LocalDate.of(2027, 1, 10));
        assertThat(overview.corePhases().get(5).weeks().get(3).startDate()).isEqualTo(LocalDate.of(2027, 10, 4));
        assertThat(overview.corePhases().get(5).weeks().get(3).endDate()).isEqualTo(LocalDate.of(2027, 10, 10));
        assertThat(overview.settings().baseBudgetForWeek(
                LocalDate.of(2027, 2, 1),
                LocalDate.of(2027, 2, 7)
        )).isEqualByComparingTo(new BigDecimal("8.00"));
        assertThat(overview.settings().baseBudgetForWeek(
                LocalDate.of(2027, 7, 5),
                LocalDate.of(2027, 7, 11)
        )).isEqualByComparingTo(new BigDecimal("13.50"));
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void rendersPlanViewAndAllowsEditingSettingsPhasesAndWeeks() throws Exception {
        PlanOverview initial = planService.loadOverview();
        long phaseId = initial.corePhases().get(0).phase().id();
        long weekId = initial.corePhases().get(0).weeks().get(0).id();

        mockMvc.perform(get("/plan"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("mooc.fi Java Programming")))
                .andExpect(content().string(containsString("PortSwigger Web Security Academy")))
                .andExpect(content().string(containsString("AWS Cloud Practitioner")));

        mockMvc.perform(post("/plan/settings")
                        .with(csrf())
                        .param("studentName", "Nadir B.")
                        .param("careerGoal", "Backend Engineering Internship")
                        .param("termWeeklyHours", "8.5")
                        .param("summerWeeklyHours", "14.0")
                        .param("examPrepWeeklyHours", "2.0")
                        .param("expectedSlippageWeeks", "3")
                        .param("githubUsername", "nadir-belarbi"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));

        mockMvc.perform(post("/plan/phases/" + phaseId)
                        .with(csrf())
                        .param("title", "Weeks 1–8 · Java & SQL Core")
                        .param("dateRangeLabel", "Jan 4 – Feb 28")
                        .param("focusSummary", "Java 21, Git, Linux CLI, PostgreSQL")
                        .param("gateDescription", "Web app + DB + CI + live URL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan#phase-" + phaseId));

        mockMvc.perform(post("/plan/weeks/" + weekId)
                        .with(csrf())
                        .param("startDate", "2027-01-03")
                        .param("endDate", "2027-01-10")
                        .param("focusTopics", "Java 21 fundamentals & CLI")
                        .param("deliverableTarget", "Finish mooc.fi parts 1-2")
                        .param("completed", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));

        mockMvc.perform(post("/plan/weeks/" + weekId + "/toggle")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));

        PlanOverview updated = planService.loadOverview();
        assertThat(updated.settings().studentName()).isEqualTo("Nadir B.");
        assertThat(updated.settings().summerWeeklyHours()).isEqualByComparingTo(new BigDecimal("14.0"));
        assertThat(updated.corePhases().get(0).phase().title()).isEqualTo("Weeks 1–8 · Java & SQL Core");
        assertThat(updated.corePhases().get(0).weeks().get(0).startDate()).isEqualTo(LocalDate.of(2027, 1, 3));
        assertThat(updated.corePhases().get(0).weeks().get(0).endDate()).isEqualTo(LocalDate.of(2027, 1, 10));
        assertThat(updated.corePhases().get(0).weeks().get(0).completed()).isFalse();
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void validatesWeekDatesEndAfterStartAndNoOverlappingWeeks() throws Exception {
        PlanOverview overview = planService.loadOverview();
        long week1Id = overview.corePhases().get(0).weeks().get(0).id();

        // end == start rejected
        mockMvc.perform(post("/plan/weeks/" + week1Id)
                        .with(csrf())
                        .param("startDate", "2027-01-04")
                        .param("endDate", "2027-01-04")
                        .param("focusTopics", "Same day")
                        .param("deliverableTarget", "Target"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("End date must be after start date.")));

        // end < start rejected
        mockMvc.perform(post("/plan/weeks/" + week1Id)
                        .with(csrf())
                        .param("startDate", "2027-01-10")
                        .param("endDate", "2027-01-04")
                        .param("focusTopics", "Reversed")
                        .param("deliverableTarget", "Target"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("End date must be after start date.")));

        // single-day overlap with Week 2 (2027-01-11..2027-01-17) rejected
        mockMvc.perform(post("/plan/weeks/" + week1Id)
                        .with(csrf())
                        .param("startDate", "2027-01-04")
                        .param("endDate", "2027-01-11")
                        .param("focusTopics", "Boundary overlap")
                        .param("deliverableTarget", "Target"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Week dates overlap with Week 2")));

        // missing week ID rejected with 404
        mockMvc.perform(post("/plan/weeks/999999")
                        .with(csrf())
                        .param("startDate", "2028-01-04")
                        .param("endDate", "2028-01-10")
                        .param("focusTopics", "Missing")
                        .param("deliverableTarget", "Target"))
                .andExpect(status().isNotFound());

        // Week 1 remains unchanged
        PlanOverview after = planService.loadOverview();
        assertThat(after.corePhases().get(0).weeks().get(0).startDate()).isEqualTo(LocalDate.of(2027, 1, 4));
        assertThat(after.corePhases().get(0).weeks().get(0).endDate()).isEqualTo(LocalDate.of(2027, 1, 10));
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void returnsNotFoundOrBadRequestForInvalidPlanMutations() throws Exception {
        mockMvc.perform(post("/plan/weeks/999999/toggle").with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/plan/phases/999999")
                        .with(csrf())
                        .param("title", "Missing")
                        .param("dateRangeLabel", "Jan")
                        .param("focusSummary", "Focus")
                        .param("gateDescription", "Gate"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/plan/settings")
                        .with(csrf())
                        .param("studentName", "")
                        .param("careerGoal", "Goal")
                        .param("termWeeklyHours", "-5")
                        .param("summerWeeklyHours", "14")
                        .param("examPrepWeeklyHours", "2")
                        .param("expectedSlippageWeeks", "3")
                        .param("githubUsername", "bad username!"))
                .andExpect(status().isBadRequest());
    }
}
