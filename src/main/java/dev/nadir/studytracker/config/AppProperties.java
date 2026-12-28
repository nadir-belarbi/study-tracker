package dev.nadir.studytracker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Auth auth, Mode mode, Github github) {

    public AppProperties {
        if (auth == null) {
            auth = new Auth("nadir", "", "", 5, 900);
        }
        if (mode == null) {
            mode = new Mode(false, "H2 (MODE=PostgreSQL, Local)");
        }
        if (github == null) {
            github = new Github("nadir-belarbi", "https://api.github.com", 900, "");
        }
    }

    public record Auth(
            String username,
            String passwordHash,
            String initialPassword,
            int maxFailedAttempts,
            long lockoutWindowSeconds
    ) {
    }

    public record Mode(
            boolean liveDefault,
            String databaseEngine
    ) {
    }

    public record Github(
            String username,
            String apiBaseUrl,
            long cacheTtlSeconds,
            String token
    ) {
        public Github {
            if (token == null) {
                token = "";
            }
        }

        @Override
        public String toString() {
            return "Github[username=" + username
                    + ", apiBaseUrl=" + apiBaseUrl
                    + ", cacheTtlSeconds=" + cacheTtlSeconds
                    + ", token=" + (token.isBlank() ? "<unset>" : "[REDACTED]")
                    + "]";
        }
    }
}
