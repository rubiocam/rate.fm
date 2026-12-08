package com.rubiocam.rate_fm.musicbrainz;

import java.util.List;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Subset of the MusicBrainz JSON web service (ws/2) that rate.fm needs. */
public final class MbModels {

    private MbModels() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ArtistCredit(String name, String joinphrase) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ReleaseGroup(
            String id,
            String title,
            @JsonProperty("primary-type") String primaryType,
            @JsonProperty("first-release-date") String firstReleaseDate,
            @JsonProperty("artist-credit") List<ArtistCredit> artistCredit) {

        /** "Artist A & Artist B" exactly as MusicBrainz credits it. */
        public String artistCreditText() {
            if (artistCredit == null || artistCredit.isEmpty()) {
                return "Unknown Artist";
            }
            return artistCredit.stream()
                    .map(c -> c.name() + (c.joinphrase() == null ? "" : c.joinphrase()))
                    .collect(Collectors.joining())
                    .trim();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ReleaseGroupSearch(@JsonProperty("release-groups") List<ReleaseGroup> releaseGroups) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Release(String id, String title, String date, String status, List<Medium> media) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ReleaseBrowse(List<Release> releases) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Medium(Integer position, String format, List<Track> tracks) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Track(Integer position, String title, Integer length, Recording recording) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Recording(String id, String title, Integer length) {
    }
}
