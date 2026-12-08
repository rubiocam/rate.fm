package com.rubiocam.rate_fm;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;
import com.rubiocam.rate_fm.musicbrainz.MbModels;
import com.rubiocam.rate_fm.support.IntegrationTest;

class AlbumRatingFlowTest extends IntegrationTest {

    static final UUID RG = UUID.fromString("b1392450-e666-3926-a536-22c65f834433");
    static final UUID REL = UUID.fromString("0b6b4ba0-d36f-47bd-b4ea-6a5b91842d29");

    @BeforeEach
    void stubMusicBrainz() {
        var credit = List.of(new MbModels.ArtistCredit("Radiohead", ""));
        when(musicBrainz.getReleaseGroup(RG)).thenReturn(Optional.of(
                new MbModels.ReleaseGroup(RG.toString(), "OK Computer", "Album", "1997-05-21", credit)));
        when(musicBrainz.findCanonicalRelease(RG)).thenReturn(Optional.of(
                new MbModels.Release(REL.toString(), "OK Computer", "1997-05-21", "Official", null)));
        when(musicBrainz.getReleaseWithTracks(REL)).thenReturn(Optional.of(new MbModels.Release(
                REL.toString(), "OK Computer", "1997-05-21", "Official", List.of(
                        new MbModels.Medium(1, "CD", List.of(
                                track(1, "Airbag", 284000),
                                track(2, "Paranoid Android", 383000),
                                track(3, "Subterranean Homesick Alien", null)))))));
    }

    static MbModels.Track track(int pos, String title, Integer length) {
        return new MbModels.Track(pos, title, length,
                new MbModels.Recording(UUID.randomUUID().toString(), title, 280000));
    }

    @Test
    void openAlbumImportsOnceAndIsPublic() throws Exception {
        mvc.perform(get("/api/albums/{id}", RG))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("OK Computer"))
                .andExpect(jsonPath("$.artistCredit").value("Radiohead"))
                .andExpect(jsonPath("$.tracks.length()").value(3))
                .andExpect(jsonPath("$.tracks[1].title").value("Paranoid Android"))
                .andExpect(jsonPath("$.tracks[2].lengthMs").value(280000)) // falls back to recording length
                .andExpect(jsonPath("$.tracks[0].myScore").doesNotExist())
                .andExpect(jsonPath("$.averageScore").doesNotExist());

        mvc.perform(get("/api/albums/{id}", RG)).andExpect(status().isOk());
        verify(musicBrainz, times(1)).getReleaseGroup(RG);
    }

    @Test
    void unknownAlbumIs404() throws Exception {
        UUID unknown = UUID.randomUUID();
        when(musicBrainz.getReleaseGroup(unknown)).thenReturn(Optional.empty());
        mvc.perform(get("/api/albums/{id}", unknown)).andExpect(status().isNotFound());
    }

    @Test
    void rateTracksSongBySong() throws Exception {
        String ada = register("ada");
        String bob = register("bob");
        long airbag = trackId(0);
        long paranoid = trackId(1);

        rate(ada, airbag, 8).andExpect(status().isOk());
        rate(ada, paranoid, 10).andExpect(status().isOk());
        rate(ada, paranoid, 9).andExpect(status().isOk()); // changing a rating replaces it
        rate(bob, paranoid, 6).andExpect(status().isOk());

        mvc.perform(get("/api/albums/{id}", RG).header("Authorization", "Bearer " + ada))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tracks[0].myScore").value(8))
                .andExpect(jsonPath("$.tracks[1].myScore").value(9))
                .andExpect(jsonPath("$.tracks[1].averageScore").value(7.5))
                .andExpect(jsonPath("$.tracks[1].ratingCount").value(2))
                .andExpect(jsonPath("$.tracks[2].ratingCount").value(0))
                .andExpect(jsonPath("$.myScore").value(8.5))
                .andExpect(jsonPath("$.myRatedCount").value(2))
                .andExpect(jsonPath("$.averageScore").value(7.75));

        mvc.perform(get("/api/me/albums").header("Authorization", "Bearer " + ada))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("OK Computer"))
                .andExpect(jsonPath("$[0].ratedTracks").value(2))
                .andExpect(jsonPath("$[0].totalTracks").value(3))
                .andExpect(jsonPath("$[0].myAverage").value(8.5));

        mvc.perform(delete("/api/tracks/{id}/rating", airbag).header("Authorization", "Bearer " + ada))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/albums/{id}", RG).header("Authorization", "Bearer " + ada))
                .andExpect(jsonPath("$.tracks[0].myScore").doesNotExist())
                .andExpect(jsonPath("$.myRatedCount").value(1));
    }

    @Test
    void ratingValidation() throws Exception {
        String ada = register("ada");
        long airbag = trackId(0);
        rate(ada, airbag, 0).andExpect(status().isBadRequest());
        rate(ada, airbag, 11).andExpect(status().isBadRequest());
        rate(ada, 999_999, 5).andExpect(status().isNotFound());
        mvc.perform(put("/api/tracks/{id}/rating", airbag).contentType(MediaType.APPLICATION_JSON)
                .content("{\"score\":5}")).andExpect(status().isUnauthorized());
    }

    @Test
    void searchMapsMusicBrainzResults() throws Exception {
        when(musicBrainz.searchReleaseGroups(any(), any(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(List.of(new MbModels.ReleaseGroup(RG.toString(), "OK Computer", "Album", "1997-05-21",
                        List.of(new MbModels.ArtistCredit("Radiohead", "")))));
        mvc.perform(get("/api/albums/search").param("q", "ok computer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].releaseGroupMbid").value(RG.toString()))
                .andExpect(jsonPath("$[0].coverUrl").value(
                        "https://coverartarchive.org/release-group/" + RG + "/front-250"));
    }

    private String register(String name) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + name + "@example.com\",\"password\":\"password123\",\"username\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private long trackId(int index) throws Exception {
        String body = mvc.perform(get("/api/albums/{id}", RG)).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.tracks[" + index + "].id")).longValue();
    }

    private org.springframework.test.web.servlet.ResultActions rate(String token, long trackId, int score)
            throws Exception {
        return mvc.perform(put("/api/tracks/{id}/rating", trackId).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"score\":" + score + "}"));
    }
}
