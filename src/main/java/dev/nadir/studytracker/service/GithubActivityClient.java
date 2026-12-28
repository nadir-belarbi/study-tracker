package dev.nadir.studytracker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.nadir.studytracker.config.AppProperties;
import dev.nadir.studytracker.config.RuntimeModeService;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class GithubActivityClient {

    private static final int MAX_REPOS_TO_SCAN = 6;
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(5);

    private final AppProperties appProperties;
    private final RuntimeModeService runtimeModeService;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final HttpClient httpClient;
    private final Map<String, CachedSnapshot> cache = new ConcurrentHashMap<>();

    public GithubActivityClient(
            AppProperties appProperties,
            RuntimeModeService runtimeModeService,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.appProperties = appProperties;
        this.runtimeModeService = runtimeModeService;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(HTTP_TIMEOUT)
                .build();
    }

    public GithubCommitSnapshot fetchRecentDailyCommits(String requestedUsername, int days) {
        LocalDate endDate = LocalDate.now(clock);
        LocalDate startDate = endDate.minusDays(days - 1L);
        String username = sanitizeUsername(requestedUsername);

        if (!runtimeModeService.isLiveMode()) {
            return buildEmptySnapshot(
                    username,
                    startDate,
                    days,
                    false,
                    "Demo Mode active — switch to Live Mode in the top bar to query public GitHub commits for @" + username + "."
            );
        }

        Instant now = clock.instant();
        String cacheKey = username + ":" + days + ":" + endDate;
        CachedSnapshot cached = cache.get(cacheKey);
        if (cached != null && now.isBefore(cached.expiresAt())) {
            return cached.snapshot();
        }

        GithubCommitSnapshot fetched = queryLiveGithubApi(username, startDate, endDate, days);
        if (fetched.liveSource()) {
            Duration ttl = Duration.ofSeconds(Math.max(30L, appProperties.github().cacheTtlSeconds()));
            cache.put(cacheKey, new CachedSnapshot(fetched, now.plus(ttl)));
        }
        return fetched;
    }

    private GithubCommitSnapshot queryLiveGithubApi(
            String username,
            LocalDate startDate,
            LocalDate endDate,
            int days
    ) {
        String baseUrl = trimTrailingSlash(appProperties.github().apiBaseUrl());
        String encodedUser = URLEncoder.encode(username, StandardCharsets.UTF_8);
        Instant sinceInstant = startDate.atStartOfDay(ZoneOffset.UTC).toInstant();

        try {
            HttpResponse<String> reposResponse = sendGet(
                    baseUrl + "/users/" + encodedUser + "/repos?type=owner&sort=pushed&per_page=8"
            );
            if (reposResponse.statusCode() == 403 || reposResponse.statusCode() == 429) {
                return buildEmptySnapshot(
                        username,
                        startDate,
                        days,
                        false,
                        "GitHub API rate limit reached (HTTP " + reposResponse.statusCode()
                                + "). Set optional GITHUB_TOKEN to raise the limit."
                );
            }
            if (reposResponse.statusCode() != 200) {
                return buildEmptySnapshot(
                        username,
                        startDate,
                        days,
                        false,
                        "GitHub API returned HTTP " + reposResponse.statusCode() + " for @" + username + "."
                );
            }

            JsonNode reposArray = objectMapper.readTree(reposResponse.body());
            List<String> activeRepoNames = selectActivePublicRepos(reposArray, sinceInstant);

            Map<LocalDate, Integer> countsByDate = new HashMap<>();
            Set<String> seenShas = new HashSet<>();

            for (String fullName : activeRepoNames) {
                String commitsUrl = baseUrl + "/repos/" + fullName
                        + "/commits?author=" + encodedUser
                        + "&since=" + URLEncoder.encode(sinceInstant.toString(), StandardCharsets.UTF_8)
                        + "&per_page=100";
                HttpResponse<String> commitsResp = sendGet(commitsUrl);
                if (commitsResp.statusCode() == 200) {
                    accumulateCommits(objectMapper.readTree(commitsResp.body()), seenShas, countsByDate);
                }
            }

            return buildSnapshotFromCounts(
                    username,
                    startDate,
                    endDate,
                    days,
                    countsByDate,
                    activeRepoNames.size()
            );
        } catch (IOException ex) {
            return buildEmptySnapshot(
                    username,
                    startDate,
                    days,
                    false,
                    "GitHub API unreachable (" + ex.getClass().getSimpleName() + "). Showing empty commit series."
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return buildEmptySnapshot(
                    username,
                    startDate,
                    days,
                    false,
                    "GitHub API request interrupted."
            );
        }
    }

    private List<String> selectActivePublicRepos(JsonNode reposArray, Instant sinceInstant) {
        List<String> selected = new ArrayList<>();
        if (reposArray == null || !reposArray.isArray()) {
            return selected;
        }
        for (JsonNode repo : reposArray) {
            if (selected.size() >= MAX_REPOS_TO_SCAN) {
                break;
            }
            boolean isPrivate = repo.path("private").asBoolean(false);
            boolean isFork = repo.path("fork").asBoolean(false);
            String fullName = repo.path("full_name").asText("");
            String pushedAtRaw = repo.path("pushed_at").asText("");
            if (isPrivate || isFork || fullName.isBlank() || !fullName.contains("/")) {
                continue;
            }
            if (!pushedAtRaw.isBlank() && parseInstantSafely(pushedAtRaw).isBefore(sinceInstant)) {
                continue;
            }
            selected.add(fullName);
        }
        return selected;
    }

    private void accumulateCommits(
            JsonNode commitsArray,
            Set<String> seenShas,
            Map<LocalDate, Integer> countsByDate
    ) {
        if (commitsArray == null || !commitsArray.isArray()) {
            return;
        }
        for (JsonNode commitNode : commitsArray) {
            String sha = commitNode.path("sha").asText("");
            if (sha.isBlank() || !seenShas.add(sha)) {
                continue;
            }
            String dateStr = commitNode.path("commit").path("author").path("date").asText("");
            if (!dateStr.isBlank()) {
                LocalDate commitDate = parseInstantSafely(dateStr).atZone(clock.getZone()).toLocalDate();
                countsByDate.merge(commitDate, 1, Integer::sum);
            }
        }
    }

    private GithubCommitSnapshot buildSnapshotFromCounts(
            String username,
            LocalDate startDate,
            LocalDate endDate,
            int days,
            Map<LocalDate, Integer> countsByDate,
            int scannedRepos
    ) {
        int maxDaily = 0;
        int totalCommits = 0;
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            int c = countsByDate.getOrDefault(date, 0);
            totalCommits += c;
            if (c > maxDaily) {
                maxDaily = c;
            }
        }

        int scaleMax = Math.max(1, maxDaily);
        List<DailyCommitBar> bars = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            int count = countsByDate.getOrDefault(date, 0);
            int height = count == 0 ? 2 : Math.max(6, Math.round((count * 100.0f) / scaleMax));
            int x = 28 + (i * 22);
            int y = 120 - height;
            bars.add(new DailyCommitBar(date, count, x, y, height));
        }

        String msg = "Live Mode · Queried " + scannedRepos + " public repos for @" + username
                + " (" + startDate + " → " + endDate + ").";
        return new GithubCommitSnapshot(username, true, msg, totalCommits, scannedRepos, bars);
    }

    private static GithubCommitSnapshot buildEmptySnapshot(
            String username,
            LocalDate startDate,
            int days,
            boolean liveSource,
            String statusMessage
    ) {
        List<DailyCommitBar> bars = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            bars.add(new DailyCommitBar(date, 0, 28 + (i * 22), 118, 2));
        }
        return new GithubCommitSnapshot(username, liveSource, statusMessage, 0, 0, bars);
    }

    private HttpResponse<String> sendGet(String url) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(HTTP_TIMEOUT)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "study-tracker/1.0.2")
                .GET();
        String token = appProperties.github().token();
        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token.trim());
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String sanitizeUsername(String candidate) {
        String source = (candidate == null || candidate.isBlank())
                ? appProperties.github().username()
                : candidate.trim();
        if (!source.matches("^[A-Za-z0-9-]+$")) {
            return "nadir-belarbi";
        }
        return source;
    }

    private static Instant parseInstantSafely(String iso) {
        try {
            return Instant.parse(iso);
        } catch (RuntimeException ex) {
            return Instant.EPOCH;
        }
    }

    private static String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private record CachedSnapshot(GithubCommitSnapshot snapshot, Instant expiresAt) {
    }

    public record DailyCommitBar(LocalDate date, int count, int x, int y, int height) {
    }

    public record GithubCommitSnapshot(
            String username,
            boolean liveSource,
            String statusMessage,
            int totalCommits,
            int scannedRepos,
            List<DailyCommitBar> dailyBars
    ) {
    }
}
