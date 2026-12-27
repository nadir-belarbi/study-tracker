package dev.nadir.studytracker.web;

import dev.nadir.studytracker.domain.ResourceStatus;
import dev.nadir.studytracker.service.GateService;
import dev.nadir.studytracker.service.ResourceService;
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
        "spring.datasource.url=jdbc:h2:mem:m5gates;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class GateAndResourceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GateService gateService;

    @Autowired
    private ResourceService resourceService;

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void managesGateChecklistsAndValidatesEvidenceLinks() throws Exception {
        GateService.PhaseGateSection firstSection = gateService.loadGateSections().get(0);
        long phaseId = firstSection.phase().id();
        long itemId = firstSection.items().get(0).id();

        mockMvc.perform(get("/gates"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Phase Gate Checklists")));

        mockMvc.perform(post("/gates/items/" + itemId + "/toggle").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/gates"));

        mockMvc.perform(post("/gates/phases/" + phaseId + "/items")
                        .with(csrf())
                        .param("label", "Zero HIGH/CRITICAL unpatched CVEs in Trivy"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/gates#gate-phase-" + phaseId));

        mockMvc.perform(post("/gates/phases/" + phaseId + "/evidence")
                        .with(csrf())
                        .param("repoUrl", "https://github.com/nadir-belarbi/study-tracker")
                        .param("liveUrl", "https://study-tracker.example.dev")
                        .param("writeupUrl", "https://nadir.example.dev/writeup-1")
                        .param("gateCompleted", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/gates#gate-phase-" + phaseId));

        GateService.PhaseGateSection refreshed = gateService.loadGateSections().get(0);
        assertThat(refreshed.gatePassed()).isTrue();
        assertThat(refreshed.phase().repoUrl()).isEqualTo("https://github.com/nadir-belarbi/study-tracker");
        assertThat(refreshed.items()).hasSize(firstSection.items().size() + 1);

        long addedItemId = refreshed.items().get(refreshed.items().size() - 1).id();
        mockMvc.perform(post("/gates/items/" + addedItemId + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/gates"));

        mockMvc.perform(post("/gates/phases/" + phaseId + "/evidence")
                        .with(csrf())
                        .param("repoUrl", "javascript:alert(1)"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void filtersUpdatesAddsAndDeletesResourcesWhileBlockingUnsafeUrls() throws Exception {
        ResourceService.ResourceBoard initial = resourceService.loadBoard(null, null);
        long phaseId = initial.phases().get(0).id();
        ResourceService.ResourceRow firstRow = initial.rows().get(0);

        mockMvc.perform(get("/resources"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("mooc.fi Java Programming")))
                .andExpect(content().string(containsString("LangGraph Docs")));

        mockMvc.perform(post("/resources/" + firstRow.item().id())
                        .with(csrf())
                        .param("title", firstRow.item().title())
                        .param("url", firstRow.item().url())
                        .param("category", "Java 21")
                        .param("status", "DOING")
                        .param("hoursSpent", "6.50")
                        .param("notes", "Finished Parts 1-3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/resources"));

        ResourceService.ResourceBoard filteredDoing = resourceService.loadBoard(phaseId, ResourceStatus.DOING);
        assertThat(filteredDoing.rows()).hasSize(1);
        assertThat(filteredDoing.doingCount()).isEqualTo(1);

        mockMvc.perform(post("/resources")
                        .with(csrf())
                        .param("phaseId", String.valueOf(phaseId))
                        .param("title", "Effective Java Notes")
                        .param("url", "https://dev.java/learn/")
                        .param("category", "Java")
                        .param("status", "TODO")
                        .param("hoursSpent", "1.00")
                        .param("notes", "Reference guide"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/resources"));

        ResourceService.ResourceBoard afterAdd = resourceService.loadBoard(phaseId, null);
        long lastResId = afterAdd.rows().get(afterAdd.rows().size() - 1).item().id();

        mockMvc.perform(post("/resources/" + lastResId + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/resources"));

        mockMvc.perform(post("/resources")
                        .with(csrf())
                        .param("phaseId", String.valueOf(phaseId))
                        .param("title", "XSS Link")
                        .param("url", "javascript:alert(1)")
                        .param("category", "Security")
                        .param("status", "TODO")
                        .param("hoursSpent", "0"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/gates/items/999999/toggle").with(csrf()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/resources/999999/delete").with(csrf()))
                .andExpect(status().isNotFound());
    }
}
