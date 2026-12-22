package com.dsaviz.service;

import com.dsaviz.config.AppProperties;
import com.dsaviz.exception.TooManyRequestsException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthRateLimitService {

    private final AppProperties.RateLimit properties;
    private final Map<String, ArrayDeque<Instant>> buckets = new ConcurrentHashMap<>();

    public AuthRateLimitService(AppProperties appProperties) {
        this.properties = appProperties.getRateLimit();
        if (properties.getWindowSeconds() < 1
                || properties.getMaxRequestsPerIp() < 1
                || properties.getMaxRequestsPerIdentifier() < 1
                || properties.getMaxBuckets() < 2
                || properties.getCleanupIntervalMs() < 1) {
            throw new IllegalStateException("Auth rate-limit settings must be positive.");
        }
    }

    public synchronized void check(String action, String clientIp, String identifier) {
        Instant now = Instant.now();
        Instant windowStart = now.minusSeconds(properties.getWindowSeconds());
        String ipKey = key(action, "ip", clientIp);
        String identifierKey = key(action, "identifier", identifier);
        ArrayDeque<Instant> ipRequests = getActiveRequests(ipKey, windowStart);
        ArrayDeque<Instant> identifierRequests = getActiveRequests(identifierKey, windowStart);

        enforce(ipRequests, properties.getMaxRequestsPerIp(), now);
        enforce(identifierRequests, properties.getMaxRequestsPerIdentifier(), now);

        int newBuckets = (ipRequests == null ? 1 : 0)
                + (identifierRequests == null ? 1 : 0);
        ensureCapacity(newBuckets, windowStart);

        buckets.computeIfAbsent(ipKey, ignored -> new ArrayDeque<>()).addLast(now);
        buckets.computeIfAbsent(identifierKey, ignored -> new ArrayDeque<>()).addLast(now);
    }

    @Scheduled(fixedDelayString = "${app.rate-limit.cleanup-interval-ms:900000}")
    public synchronized void purgeExpired() {
        Instant windowStart = Instant.now().minusSeconds(properties.getWindowSeconds());
        buckets.entrySet().removeIf(entry -> {
            removeExpired(entry.getValue(), windowStart);
            return entry.getValue().isEmpty();
        });
    }

    private ArrayDeque<Instant> getActiveRequests(String key, Instant windowStart) {
        ArrayDeque<Instant> requests = buckets.get(key);
        if (requests != null) {
            removeExpired(requests, windowStart);
            if (requests.isEmpty()) {
                buckets.remove(key);
                return null;
            }
        }
        return requests;
    }

    private void enforce(ArrayDeque<Instant> requests, int limit, Instant now) {
        if (requests == null || requests.size() < limit) {
            return;
        }
        Instant retryAt = requests.getFirst().plusSeconds(properties.getWindowSeconds());
        long retryAfter = Math.max(1, Duration.between(now, retryAt).toSeconds() + 1);
        throw new TooManyRequestsException("Too many authentication attempts. Try again later.", retryAfter);
    }

    private void ensureCapacity(int newBuckets, Instant windowStart) {
        if (buckets.size() + newBuckets <= properties.getMaxBuckets()) {
            return;
        }
        buckets.entrySet().removeIf(entry -> {
            removeExpired(entry.getValue(), windowStart);
            return entry.getValue().isEmpty();
        });
        if (buckets.size() + newBuckets > properties.getMaxBuckets()) {
            throw new TooManyRequestsException("Authentication service is busy. Try again later.",
                    properties.getWindowSeconds());
        }
    }

    private static void removeExpired(ArrayDeque<Instant> requests, Instant windowStart) {
        while (!requests.isEmpty() && !requests.getFirst().isAfter(windowStart)) {
            requests.removeFirst();
        }
    }

    private static String key(String action, String dimension, String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return action + ":" + dimension + ":" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required but unavailable.");
        }
    }
}
