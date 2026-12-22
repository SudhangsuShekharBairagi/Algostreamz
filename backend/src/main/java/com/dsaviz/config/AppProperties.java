package com.dsaviz.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String frontendUrl = "";
    private final Cors cors = new Cors();
    private final RateLimit rateLimit = new RateLimit();

    public String getFrontendUrl() {
        return frontendUrl;
    }

    public void setFrontendUrl(String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    public Cors getCors() {
        return cors;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }

    public static class RateLimit {
        private int windowSeconds = 60;
        private int maxRequestsPerIp = 60;
        private int maxRequestsPerIdentifier = 10;
        private int maxBuckets = 50000;
        private long cleanupIntervalMs = 900000;

        public int getWindowSeconds() {
            return windowSeconds;
        }

        public void setWindowSeconds(int windowSeconds) {
            this.windowSeconds = windowSeconds;
        }

        public int getMaxRequestsPerIp() {
            return maxRequestsPerIp;
        }

        public void setMaxRequestsPerIp(int maxRequestsPerIp) {
            this.maxRequestsPerIp = maxRequestsPerIp;
        }

        public int getMaxRequestsPerIdentifier() {
            return maxRequestsPerIdentifier;
        }

        public void setMaxRequestsPerIdentifier(int maxRequestsPerIdentifier) {
            this.maxRequestsPerIdentifier = maxRequestsPerIdentifier;
        }

        public int getMaxBuckets() {
            return maxBuckets;
        }

        public void setMaxBuckets(int maxBuckets) {
            this.maxBuckets = maxBuckets;
        }

        public long getCleanupIntervalMs() {
            return cleanupIntervalMs;
        }

        public void setCleanupIntervalMs(long cleanupIntervalMs) {
            this.cleanupIntervalMs = cleanupIntervalMs;
        }
    }
}
