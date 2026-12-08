package com.rubiocam.rate_fm.rating;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TrackRatingRepository extends JpaRepository<TrackRating, Long> {

    record TrackStats(Long trackId, Double average, Long count) {
    }

    record MyTrackScore(Long trackId, Short score) {
    }

    record MyAlbumSummary(UUID releaseGroupMbid, String title, String artistCredit,
                          Double myAverage, Long ratedTracks, Long totalTracks, Instant lastRatedAt) {
    }

    /** Insert or update in one statement so concurrent requests can't collide on the unique key. */
    @Modifying
    @Query(value = """
            INSERT INTO track_ratings (user_id, track_id, score)
            VALUES (:userId, :trackId, :score)
            ON CONFLICT (user_id, track_id)
            DO UPDATE SET score = EXCLUDED.score, updated_at = now()
            """, nativeQuery = true)
    void upsert(long userId, long trackId, int score);

    @Modifying
    @Query("delete from TrackRating r where r.user.id = :userId and r.track.id = :trackId")
    int deleteRating(long userId, long trackId);

    @Query("""
            select new com.rubiocam.rate_fm.rating.TrackRatingRepository$TrackStats(r.track.id, avg(r.score), count(r))
            from TrackRating r where r.track.album.id = :albumId group by r.track.id
            """)
    List<TrackStats> statsForAlbum(long albumId);

    @Query("""
            select new com.rubiocam.rate_fm.rating.TrackRatingRepository$MyTrackScore(r.track.id, r.score)
            from TrackRating r where r.user.id = :userId and r.track.album.id = :albumId
            """)
    List<MyTrackScore> userScoresForAlbum(long userId, long albumId);

    @Query("""
            select new com.rubiocam.rate_fm.rating.TrackRatingRepository$MyAlbumSummary(
                a.releaseGroupMbid, a.title, a.artistCredit, avg(r.score), count(r),
                (select count(t2) from Track t2 where t2.album = a), max(r.updatedAt))
            from TrackRating r join r.track t join t.album a
            where r.user.id = :userId
            group by a
            order by max(r.updatedAt) desc
            """)
    List<MyAlbumSummary> albumSummariesForUser(long userId);
}
