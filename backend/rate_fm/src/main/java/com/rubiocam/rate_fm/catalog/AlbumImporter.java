package com.rubiocam.rate_fm.catalog;

import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.rubiocam.rate_fm.musicbrainz.MbModels;
import com.rubiocam.rate_fm.musicbrainz.MusicBrainzClient;

/**
 * Copies an album (MusicBrainz release group) and its tracklist into our database the first
 * time someone opens it. MusicBrainz calls happen outside any DB transaction.
 */
@Service
public class AlbumImporter {

    private final AlbumRepository albums;
    private final MusicBrainzClient musicBrainz;
    private final TransactionTemplate tx;

    public AlbumImporter(AlbumRepository albums, MusicBrainzClient musicBrainz, TransactionTemplate tx) {
        this.albums = albums;
        this.musicBrainz = musicBrainz;
        this.tx = tx;
    }

    /** @return our album id for this release group, importing it if needed */
    public long ensureImported(UUID releaseGroupMbid) {
        return albums.findIdByReleaseGroupMbid(releaseGroupMbid)
                .orElseGet(() -> importAlbum(releaseGroupMbid));
    }

    private long importAlbum(UUID releaseGroupMbid) {
        MbModels.ReleaseGroup group = musicBrainz.getReleaseGroup(releaseGroupMbid)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Album not found"));
        MbModels.Release canonical = musicBrainz.findCanonicalRelease(releaseGroupMbid)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Album has no releases"));
        UUID releaseMbid = UUID.fromString(canonical.id());
        MbModels.Release release = musicBrainz.getReleaseWithTracks(releaseMbid)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Release not found"));

        Album album = new Album(releaseGroupMbid, releaseMbid, group.title(), group.artistCreditText(),
                group.primaryType(), blankToNull(group.firstReleaseDate()));
        if (release.media() != null) {
            int fallbackDisc = 1;
            for (MbModels.Medium medium : release.media()) {
                int disc = medium.position() != null ? medium.position() : fallbackDisc;
                fallbackDisc++;
                if (medium.tracks() == null) {
                    continue;
                }
                for (MbModels.Track t : medium.tracks()) {
                    UUID recording = t.recording() == null ? null : UUID.fromString(t.recording().id());
                    Integer length = t.length() != null ? t.length()
                            : t.recording() == null ? null : t.recording().length();
                    album.addTrack(recording, disc, t.position(), t.title(), length);
                }
            }
        }

        try {
            return tx.execute(status -> albums.saveAndFlush(album).getId());
        } catch (DataIntegrityViolationException e) {
            // Someone else imported the same album concurrently; use theirs.
            return albums.findIdByReleaseGroupMbid(releaseGroupMbid).orElseThrow(() -> e);
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
