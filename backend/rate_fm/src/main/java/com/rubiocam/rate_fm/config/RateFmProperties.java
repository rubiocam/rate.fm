package com.rubiocam.rate_fm.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("rate-fm")
public record RateFmProperties(Jwt jwt, MusicBrainz musicbrainz, Cors cors) {

    public record Jwt(String secret, Duration ttl) {
        public Jwt {
            if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
                throw new IllegalArgumentException("rate-fm.jwt.secret must be at least 32 bytes");
            }
        }
    }

    public record MusicBrainz(String baseUrl, String userAgent, Duration minInterval) {
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
