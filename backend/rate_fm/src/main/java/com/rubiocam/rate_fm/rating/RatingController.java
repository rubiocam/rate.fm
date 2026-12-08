package com.rubiocam.rate_fm.rating;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.rubiocam.rate_fm.auth.TokenService;
import com.rubiocam.rate_fm.catalog.TrackRepository;
import com.rubiocam.rate_fm.rating.TrackRatingRepository.MyAlbumSummary;

@RestController
public class RatingController {

    public record RateRequest(@NotNull @Min(1) @Max(10) Integer score) {
    }

    public record RatingView(long trackId, int score) {
    }

    private final TrackRatingRepository ratings;
    private final TrackRepository tracks;

    public RatingController(TrackRatingRepository ratings, TrackRepository tracks) {
        this.ratings = ratings;
        this.tracks = tracks;
    }

    @PutMapping("/api/tracks/{trackId}/rating")
    @Transactional
    public RatingView rate(@PathVariable long trackId, @Valid @RequestBody RateRequest req,
                           @AuthenticationPrincipal Jwt jwt) {
        if (!tracks.existsById(trackId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Track not found");
        }
        ratings.upsert(TokenService.userId(jwt), trackId, req.score());
        return new RatingView(trackId, req.score());
    }

    @DeleteMapping("/api/tracks/{trackId}/rating")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void unrate(@PathVariable long trackId, @AuthenticationPrincipal Jwt jwt) {
        ratings.deleteRating(TokenService.userId(jwt), trackId);
    }

    /** Albums the current user has rated at least one track on, most recent first. */
    @GetMapping("/api/me/albums")
    public List<MyAlbumSummary> myAlbums(@AuthenticationPrincipal Jwt jwt) {
        return ratings.albumSummariesForUser(TokenService.userId(jwt));
    }
}
