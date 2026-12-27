package dev.nadir.studytracker.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:m1demo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.auth.password-hash=",
        "app.auth.initial-password="
})
class ZeroKeyDemoAuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void bootsCleanlyWithoutSecretsAndAllowsCsrfProtectedDemoSignIn() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Zero-Key Demo Mode")));

        mockMvc.perform(post("/auth/demo-login"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/auth/demo-login").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void redirectsAuthenticatedUserAwayFromLoginPage() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));
    }
}
