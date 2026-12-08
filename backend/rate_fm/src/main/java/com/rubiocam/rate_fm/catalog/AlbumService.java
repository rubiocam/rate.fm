package com.rubiocam.rate_fm.catalog;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.rubiocam.rate_fm.catalog.AlbumDtos.AlbumDetail;
import com.rubiocam.rate_fm.catalog.AlbumDtos.AlbumSearchResult;
import com.rubiocam.rate_fm.catalog.AlbumDtos.TrackView;
import com.rubiocam.rate_fm.musicbrainz.MusicBrainzClient;
import com.rubiocam.rate_fm.rating.TrackRatingRepository;
import com.rubiocam.rate_fm.rating.TrackRatingRepository.MyTrackScore;
import com.rubiocam.rate_fm.rating.TrackRatingRepository.TrackStats;

@Service
public class AlbumService {

    private final AlbumRepository albums;
    private final TrackRatingRepository ratings;
    private final MusicBrainzClient musicBrainz;

    public AlbumService(AlbumRepository albums, TrackRatingRepository ratings, MusicBrainzClient musicBrainz) {
        this.albums = albums;
        this.ratings = ratings;
        this.musicBrainz = musicBrainz;
    }

    public List<AlbumSearchResult> search(String title, String artist) {
        return musicBrainz.searchReleaseGroups(title, artist, 20).stream()
                .map(rg -> {
                    UUID mbid = UUID.fromString(rg.id());
                    return new AlbumSearchResult(mbid, rg.title(), rg.artistCreditText(), rg.primaryType(),
                            rg.firstReleaseDate(), Album.coverUrl(mbid));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public AlbumDetail detail(long albumId, Long userId) {
        Album album = albums.findById(albumId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Album not found"));

        Map<Long, TrackStats> stats = ratings.statsForAlbum(albumId).stream()
                .collect(Collectors.toMap(TrackStats::trackId, Function.identity()));
        Map<Long, Integer> mine = userId == null ? Map.of()
                : ratings.userScoresForAlbum(userId, albumId).stream()
                        .collect(Collectors.toMap(MyTrackScore::trackId, s -> s.score().intValue()));

        List<TrackView> tracks = album.getTracks().stream().map(t -> {
            TrackStats s = stats.get(t.getId());
            return new TrackView(t.getId(), t.getDiscNumber(), t.getPosition(), t.getTitle(), t.getLengthMs(),
                    s == null ? null : round2(s.average()), s == null ? 0 : s.count(), mine.get(t.getId()));
        }).toList();

        Double albumAverage = toNullable(stats.values().stream().mapToDouble(TrackStats::average).average());
        Double myAverage = toNullable(mine.values().stream().mapToInt(Integer::intValue).average());

        return new AlbumDetail(album.getId(), album.getReleaseGroupMbid(), album.getTitle(), album.getArtistCredit(),
                album.getPrimaryType(), album.getReleaseDate(), album.coverUrl(), tracks,
                albumAverage, myAverage, mine.size());
    }

    private static Double toNullable(OptionalDouble d) {
        return d.isPresent() ? round2(d.getAsDouble()) : null;
    }

    private static Double round2(Double d) {
        return d == null ? null : Math.round(d * 100) / 100.0;
    }
}
