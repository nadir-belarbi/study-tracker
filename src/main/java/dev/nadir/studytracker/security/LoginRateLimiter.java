package dev.nadir.studytracker.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class LoginRateLimiter {

    private static final int MAX_TRACKED_KEYS = 4096;

    private final int maxAttempts;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Deque<Instant>> attemptsByKey = new ConcurrentHashMap<>();

    public LoginRateLimiter(int maxAttempts, Duration window, Clock clock) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be >= 1");
        }
        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("window must be positive");
        }
        this.maxAttempts = maxAttempts;
        this.window = window;
        this.clock = clock;
    }

    public boolean isBlocked(String clientKey) {
        String normalized = normalizeKey(clientKey);
        Deque<Instant> bucket = attemptsByKey.get(normalized);
        if (bucket == null) {
            return false;
        }
        Instant cutoff = clock.instant().minus(window);
        synchronized (bucket) {
            evictExpired(bucket, cutoff);
            return bucket.size() >= maxAttempts;
        }
    }

    public void recordFailure(String clientKey) {
        String normalized = normalizeKey(clientKey);
        Instant now = clock.instant();
        Instant cutoff = now.minus(window);
        if (attemptsByKey.size() >= MAX_TRACKED_KEYS && !attemptsByKey.containsKey(normalized)) {
            sweepExpiredBuckets(cutoff);
            if (attemptsByKey.size() >= MAX_TRACKED_KEYS) {
                evictOldestBucket();
            }
        }
        Deque<Instant> bucket = attemptsByKey.computeIfAbsent(normalized, key -> new ArrayDeque<>());
        synchronized (bucket) {
            evictExpired(bucket, cutoff);
            bucket.addLast(now);
        }
    }

    public void reset(String clientKey) {
        attemptsByKey.remove(normalizeKey(clientKey));
    }

    public long getWindowSeconds() {
        return window.toSeconds();
    }

    private void sweepExpiredBuckets(Instant cutoff) {
        for (Map.Entry<String, Deque<Instant>> entry : attemptsByKey.entrySet()) {
            Deque<Instant> bucket = entry.getValue();
            boolean empty;
            synchronized (bucket) {
                evictExpired(bucket, cutoff);
                empty = bucket.isEmpty();
            }
            if (empty) {
                attemptsByKey.remove(entry.getKey(), bucket);
            }
        }
    }

    private void evictOldestBucket() {
        String oldestKey = null;
        Instant oldestInstant = Instant.MAX;
        for (Map.Entry<String, Deque<Instant>> entry : attemptsByKey.entrySet()) {
            Deque<Instant> bucket = entry.getValue();
            Instant lastAttempt;
            synchronized (bucket) {
                lastAttempt = bucket.peekLast();
            }
            if (lastAttempt == null) {
                attemptsByKey.remove(entry.getKey(), bucket);
                return;
            }
            if (lastAttempt.isBefore(oldestInstant)) {
                oldestInstant = lastAttempt;
                oldestKey = entry.getKey();
            }
        }
        if (oldestKey != null) {
            attemptsByKey.remove(oldestKey);
        }
    }

    private static void evictExpired(Deque<Instant> bucket, Instant cutoff) {
        while (!bucket.isEmpty() && bucket.peekFirst().isBefore(cutoff)) {
            bucket.pollFirst();
        }
    }

    private static String normalizeKey(String clientKey) {
        if (clientKey == null || clientKey.isBlank()) {
            return "unknown";
        }
        return clientKey.trim();
    }
}
