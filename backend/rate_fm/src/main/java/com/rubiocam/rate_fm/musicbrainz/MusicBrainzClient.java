package com.rubiocam.rate_fm.musicbrainz;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import com.rubiocam.rate_fm.config.RateFmProperties;

/**
 * Thin client for the MusicBrainz web service.
 * MusicBrainz allows ~1 request/second per client, so every call goes through {@link #throttle()}.
 */
@Component
public class MusicBrainzClient {

    private static final Logger log = LoggerFactory.getLogger(MusicBrainzClient.class);
    private static final int MAX_ATTEMPTS = 4;
    private static final Pattern LUCENE_SPECIAL = Pattern.compile("([+\\-!(){}\\[\\]^\"~*?:\\\\/&|])");

    private final RestClient http;
    private final long minIntervalNanos;
    private long nextAllowedNanos = 0;

    public MusicBrainzClient(RestClient.Builder builder, RateFmProperties props) {
        var mb = props.musicbrainz();
        this.http = builder
                .baseUrl(mb.baseUrl())
                .defaultHeader(HttpHeaders.USER_AGENT, mb.userAgent())
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
        this.minIntervalNanos = mb.minInterval().toNanos();
    }

    /** Search albums/EPs/etc. by title, optionally narrowed by artist name. */
    public List<MbModels.ReleaseGroup> searchReleaseGroups(String title, String artist, int limit) {
        String query = "releasegroup:(" + escape(title) + ")";
        if (artist != null && !artist.isBlank()) {
            query += " AND artist:(" + escape(artist) + ")";
        }
        String q = query;
        var result = call(() -> http.get()
                .uri(u -> u.path("/release-group").queryParam("query", q)
                        .queryParam("limit", limit).queryParam("fmt", "json").build())
                .retrieve()
                .body(MbModels.ReleaseGroupSearch.class));
        return result == null || result.releaseGroups() == null ? List.of() : result.releaseGroups();
    }

    public Optional<MbModels.ReleaseGroup> getReleaseGroup(UUID releaseGroupMbid) {
        return callOptional(() -> http.get()
                .uri(u -> u.path("/release-group/{id}").queryParam("inc", "artist-credits")
                        .queryParam("fmt", "json").build(releaseGroupMbid))
                .retrieve()
                .body(MbModels.ReleaseGroup.class));
    }

    /**
     * The release whose tracklist represents the album: the earliest-dated official release,
     * falling back to any release if none are marked official.
     */
    public Optional<MbModels.Release> findCanonicalRelease(UUID releaseGroupMbid) {
        List<MbModels.Release> releases = browseReleases(releaseGroupMbid, "official");
        if (releases.isEmpty()) {
            releases = browseReleases(releaseGroupMbid, null);
        }
        return releases.stream().min(Comparator.comparing(
                MbModels.Release::date, Comparator.nullsLast(Comparator.<String>naturalOrder()))
                .thenComparing(MbModels.Release::id));
    }

    public Optional<MbModels.Release> getReleaseWithTracks(UUID releaseMbid) {
        return callOptional(() -> http.get()
                .uri(u -> u.path("/release/{id}").queryParam("inc", "recordings")
                        .queryParam("fmt", "json").build(releaseMbid))
                .retrieve()
                .body(MbModels.Release.class));
    }

    private List<MbModels.Release> browseReleases(UUID releaseGroupMbid, String status) {
        var result = call(() -> http.get()
                .uri(u -> {
                    u.path("/release").queryParam("release-group", releaseGroupMbid)
                            .queryParam("limit", 100).queryParam("fmt", "json");
                    if (status != null) {
                        u.queryParam("status", status);
                    }
                    return u.build();
                })
                .retrieve()
                .body(MbModels.ReleaseBrowse.class));
        if (result == null || result.releases() == null) {
            return List.of();
        }
        // Blank dates sort as "unknown", i.e. last
        return result.releases().stream()
                .map(r -> r.date() == null || r.date().isBlank()
                        ? new MbModels.Release(r.id(), r.title(), null, r.status(), r.media()) : r)
                .toList();
    }

    private <T> Optional<T> callOptional(Supplier<T> request) {
        try {
            return Optional.ofNullable(call(request));
        } catch (ResponseStatusException e) {
            if (e.getCause() instanceof HttpClientErrorException.NotFound
                    || e.getCause() instanceof HttpClientErrorException.BadRequest) {
                return Optional.empty();
            }
            throw e;
        }
    }

    private <T> T call(Supplier<T> request) {
        for (int attempt = 1; ; attempt++) {
            throttle();
            try {
                return request.get();
            } catch (HttpServerErrorException.ServiceUnavailable e) {
                // MusicBrainz answers 503 when it is rate limiting us: back off and retry.
                if (attempt >= MAX_ATTEMPTS) {
                    log.warn("MusicBrainz still busy after {} attempts", attempt);
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                            "MusicBrainz is busy, please try again shortly", e);
                }
                backOff(minIntervalNanos * 2L * attempt);
            } catch (HttpClientErrorException.NotFound | HttpClientErrorException.BadRequest e) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "MusicBrainz request failed", e);
            } catch (RestClientException e) {
                log.warn("MusicBrainz request failed: {}", e.toString());
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "MusicBrainz request failed", e);
            }
        }
    }

    /** Push the next allowed request time further out (applies to all callers). */
    private synchronized void backOff(long extraNanos) {
        nextAllowedNanos = Math.max(nextAllowedNanos, System.nanoTime() + extraNanos);
    }

    private synchronized void throttle() {
        long waitNanos = nextAllowedNanos - System.nanoTime();
        if (waitNanos > 0) {
            try {
                TimeUnit.NANOSECONDS.sleep(waitNanos);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Interrupted", e);
            }
        }
        nextAllowedNanos = System.nanoTime() + minIntervalNanos;
    }

    static String escape(String text) {
        return LUCENE_SPECIAL.matcher(text.trim()).replaceAll("\\\\$1");
    }
}
