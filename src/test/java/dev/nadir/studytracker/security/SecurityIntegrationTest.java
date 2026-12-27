package dev.nadir.studytracker.security;

import org.junit.jupiter.api.BeforeEach;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:m1sec;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.auth.username=nadir",
        "app.auth.initial-password=TestPassword!2026",
        "app.auth.max-failed-attempts=3",
        "app.auth.lockout-window-seconds=900"
})
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LoginRateLimiter loginRateLimiter;

    @BeforeEach
    void resetLimiter() {
        loginRateLimiter.reset("127.0.0.1");
        loginRateLimiter.reset("203.0.113.55");
    }

    @Test
    void redirectsUnauthenticatedUserToLoginWithStrictSecurityHeaders() throws Exception {
        mockMvc.perform(get("/plan"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    }

    @Test
    void enforcesCsrfOnLoginAndAuthenticatesValidBcryptCredentials() throws Exception {
        mockMvc.perform(post("/login")
                        .param("username", "nadir")
                        .param("password", "TestPassword!2026"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "nadir")
                        .param("password", "TestPassword!2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));
    }

    @Test
    void enforcesRateLimitHttp429AfterRepeatedFailedLogins() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/login")
                            .with(csrf())
                            .with(req -> {
                                req.setRemoteAddr("203.0.113.55");
                                return req;
                            })
                            .param("username", "nadir")
                            .param("password", "wrong-password"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login?error"));
        }

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .with(req -> {
                            req.setRemoteAddr("203.0.113.55");
                            return req;
                        })
                        .param("username", "nadir")
                        .param("password", "TestPassword!2026"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"));
    }

    @Test
    void forbidsDemoLoginEndpointWhenExplicitCredentialsAreConfigured() throws Exception {
        mockMvc.perform(post("/auth/demo-login").with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void rendersAuthenticatedPlanPageAndPreventsOpenRedirectOnModeToggle() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));

        mockMvc.perform(get("/plan"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("DAW Study Tracker")));

        mockMvc.perform(post("/mode/toggle")
                        .with(csrf())
                        .param("returnTo", "//evil.example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));

        mockMvc.perform(post("/mode/toggle")
                        .with(csrf())
                        .param("returnTo", "/\t/evil.example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));

        mockMvc.perform(post("/mode/toggle")
                        .with(csrf())
                        .param("returnTo", "/\r\nSet-Cookie:pwned=1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/plan"));
    }
}
