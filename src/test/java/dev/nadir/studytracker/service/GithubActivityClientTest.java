package dev.nadir.studytracker.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import dev.nadir.studytracker.config.AppProperties;
import dev.nadir.studytracker.config.RuntimeModeService;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GithubActivityClientTest {

    private HttpServer stubServer;
    private String baseUrl;

    @BeforeEach
    void startStubServer() throws IOException {
        stubServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        baseUrl = "http://127.0.0.1:" + stubServer.getAddress().getPort();
    }

    @AfterEach
    void stopStubServer() {
        if (stubServer != null) {
            stubServer.stop(0);
        }
    }

    @Test
    void returnsExplicitDemoModeNoticeWithoutExternalCallsWhenLiveModeIsDisabled() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-27T11:00:00Z"), ZoneOffset.UTC);
        AppProperties props = new AppProperties(
                null,
                new AppProperties.Mode(false, "H2"),
                new AppProperties.Github("nadir-belarbi", baseUrl, 900, "")
        );
        RuntimeModeService modeService = new RuntimeModeService(props);
        GithubActivityClient client = new GithubActivityClient(props, modeService, new ObjectMapper(), clock);

        GithubActivityClient.GithubCommitSnapshot snapshot = client.fetchRecentDailyCommits("nadir-belarbi", 14);

        assertThat(snapshot.liveSource()).isFalse();
        assertThat(snapshot.totalCommits()).isZero();
        assertThat(snapshot.statusMessage()).contains("Demo Mode");
        assertThat(snapshot.dailyBars()).hasSize(14);
    }

    @Test
    void aggregatesDeduplicatedPublicRepoCommitsAndCachesLiveResults() {
        stubServer.createContext("/users/nadir-belarbi/repos", exchange -> {
            String json = """
                    [
                      {"full_name":"nadir-belarbi/study-tracker","private":false,"fork":false,"pushed_at":"2026-12-27T10:30:00Z"},
                      {"full_name":"nadir-belarbi/forked-repo","private":false,"fork":true,"pushed_at":"2026-12-27T10:30:00Z"}
                    ]
                    """;
            respond(exchange, 200, json);
        });
        stubServer.createContext("/repos/nadir-belarbi/study-tracker/commits", exchange -> {
            String json = """
                    [
                      {"sha":"aaa111","commit":{"author":{"date":"2026-12-27T09:15:00Z"}}},
                      {"sha":"aaa111","commit":{"author":{"date":"2026-12-27T09:15:00Z"}}},
                      {"sha":"bbb222","commit":{"author":{"date":"2026-12-26T18:00:00Z"}}}
                    ]
                    """;
            respond(exchange, 200, json);
        });
        stubServer.start();

        Clock clock = Clock.fixed(Instant.parse("2026-12-27T11:00:00Z"), ZoneOffset.UTC);
        AppProperties props = new AppProperties(
                null,
                new AppProperties.Mode(true, "H2"),
                new AppProperties.Github("nadir-belarbi", baseUrl, 900, "")
        );
        RuntimeModeService modeService = new RuntimeModeService(props);
        GithubActivityClient client = new GithubActivityClient(props, modeService, new ObjectMapper(), clock);

        GithubActivityClient.GithubCommitSnapshot first = client.fetchRecentDailyCommits("nadir-belarbi", 7);
        GithubActivityClient.GithubCommitSnapshot cached = client.fetchRecentDailyCommits("nadir-belarbi", 7);

        assertThat(first.liveSource()).isTrue();
        assertThat(first.totalCommits()).isEqualTo(2);
        assertThat(first.scannedRepos()).isEqualTo(1);
        assertThat(cached.totalCommits()).isEqualTo(2);
    }

    @Test
    void degradesGracefullyWhenGithubReturnsRateLimitHttp429() {
        stubServer.createContext("/users/nadir-belarbi/repos", exchange -> respond(exchange, 429, "{}"));
        stubServer.start();

        Clock clock = Clock.fixed(Instant.parse("2026-12-27T11:00:00Z"), ZoneOffset.UTC);
        AppProperties props = new AppProperties(
                null,
                new AppProperties.Mode(true, "H2"),
                new AppProperties.Github("nadir-belarbi", baseUrl, 900, "")
        );
        RuntimeModeService modeService = new RuntimeModeService(props);
        GithubActivityClient client = new GithubActivityClient(props, modeService, new ObjectMapper(), clock);

        GithubActivityClient.GithubCommitSnapshot snapshot = client.fetchRecentDailyCommits("bad handle!", 7);

        assertThat(snapshot.username()).isEqualTo("nadir-belarbi");
        assertThat(snapshot.liveSource()).isFalse();
        assertThat(snapshot.statusMessage()).contains("rate limit");
    }

    @Test
    void sendsBearerTokenWhenConfiguredAndRedactsItFromToStringAndStatus() {
        AtomicReference<String> seenAuthHeader = new AtomicReference<>("");
        stubServer.createContext("/users/nadir-belarbi/repos", exchange -> {
            seenAuthHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            respond(exchange, 429, "{}");
        });
        stubServer.start();

        String fakeSecret = "test-placeholder-token-value-123";
        AppProperties.Github githubProps = new AppProperties.Github("nadir-belarbi", baseUrl, 900, fakeSecret);
        assertThat(githubProps.toString()).doesNotContain(fakeSecret).contains("[REDACTED]");

        Clock clock = Clock.fixed(Instant.parse("2026-12-28T11:00:00Z"), ZoneOffset.UTC);
        AppProperties props = new AppProperties(null, new AppProperties.Mode(true, "H2"), githubProps);
        RuntimeModeService modeService = new RuntimeModeService(props);
        GithubActivityClient client = new GithubActivityClient(props, modeService, new ObjectMapper(), clock);

        GithubActivityClient.GithubCommitSnapshot snapshot = client.fetchRecentDailyCommits("nadir-belarbi", 7);

        assertThat(seenAuthHeader.get()).isEqualTo("Bearer " + fakeSecret);
        assertThat(snapshot.statusMessage()).doesNotContain(fakeSecret).contains("GITHUB_TOKEN");
    }

    @Test
    void omitsAuthorizationHeaderWhenTokenIsUnset() {
        AtomicReference<String> seenAuthHeader = new AtomicReference<>("SENTINEL");
        stubServer.createContext("/users/nadir-belarbi/repos", exchange -> {
            seenAuthHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            respond(exchange, 200, "[]");
        });
        stubServer.start();

        Clock clock = Clock.fixed(Instant.parse("2026-12-28T11:00:00Z"), ZoneOffset.UTC);
        AppProperties props = new AppProperties(
                null,
                new AppProperties.Mode(true, "H2"),
                new AppProperties.Github("nadir-belarbi", baseUrl, 900, "")
        );
        RuntimeModeService modeService = new RuntimeModeService(props);
        GithubActivityClient client = new GithubActivityClient(props, modeService, new ObjectMapper(), clock);

        client.fetchRecentDailyCommits("nadir-belarbi", 7);
        assertThat(seenAuthHeader.get()).isNull();
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
