package com.rubiocam.rate_fm.rating;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.rubiocam.rate_fm.catalog.Track;
import com.rubiocam.rate_fm.user.User;

/** One user's score for one track, 1..10 (displayed as half-stars). Written via upsert in the repository. */
@Entity
@Table(name = "track_ratings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TrackRating {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "track_id")
    private Track track;

    private short score;
    private Instant createdAt;
    private Instant updatedAt;
}
