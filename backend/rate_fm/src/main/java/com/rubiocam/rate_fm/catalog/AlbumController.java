package com.rubiocam.rate_fm.catalog;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.rubiocam.rate_fm.auth.TokenService;
import com.rubiocam.rate_fm.catalog.AlbumDtos.AlbumDetail;
import com.rubiocam.rate_fm.catalog.AlbumDtos.AlbumSearchResult;

@RestController
@RequestMapping("/api/albums")
public class AlbumController {

    private final AlbumService albums;
    private final AlbumImporter importer;

    public AlbumController(AlbumService albums, AlbumImporter importer) {
        this.albums = albums;
        this.importer = importer;
    }

    /** Live search against MusicBrainz; nothing is stored until an album is opened. */
    @GetMapping("/search")
    public List<AlbumSearchResult> search(@RequestParam @NotBlank @Size(max = 200) String q,
                                          @RequestParam(required = false) @Size(max = 200) String artist) {
        return albums.search(q, artist);
    }

    /** Album + tracklist with ratings. Imports from MusicBrainz on first view. */
    @GetMapping("/{releaseGroupMbid}")
    public AlbumDetail get(@PathVariable UUID releaseGroupMbid, @AuthenticationPrincipal Jwt jwt) {
        long albumId = importer.ensureImported(releaseGroupMbid);
        return albums.detail(albumId, TokenService.userId(jwt));
    }
}
