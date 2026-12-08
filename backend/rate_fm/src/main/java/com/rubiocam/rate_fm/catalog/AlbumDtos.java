package com.rubiocam.rate_fm.catalog;

import java.util.List;
import java.util.UUID;

public final class AlbumDtos {

    private AlbumDtos() {
    }

    public record AlbumSearchResult(UUID releaseGroupMbid, String title, String artistCredit,
                                    String primaryType, String releaseDate, String coverUrl) {
    }

    /**
     * @param averageScore mean of every user's score for this track (1..10), null if unrated
     * @param myScore      the requesting user's score, null if anonymous or unrated
     */
    public record TrackView(Long id, int discNumber, int position, String title, Integer lengthMs,
                            Double averageScore, long ratingCount, Integer myScore) {
    }

    /**
     * @param averageScore mean of the per-track community averages, over tracks that have ratings
     * @param myScore      mean of the requesting user's track scores on this album
     */
    public record AlbumDetail(Long id, UUID releaseGroupMbid, String title, String artistCredit,
                              String primaryType, String releaseDate, String coverUrl,
                              List<TrackView> tracks, Double averageScore, Double myScore, int myRatedCount) {
    }
}
