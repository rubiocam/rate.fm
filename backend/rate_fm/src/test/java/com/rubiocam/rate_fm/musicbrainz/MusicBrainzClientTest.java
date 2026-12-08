package com.rubiocam.rate_fm.musicbrainz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import com.rubiocam.rate_fm.config.RateFmProperties;

class MusicBrainzClientTest {

    static final String BASE = "https://mb.test/ws/2";
    static final UUID RG = UUID.fromString("b1392450-e666-3926-a536-22c65f834433");

    MockRestServiceServer server;
    MusicBrainzClient client;

    @BeforeEach
    void setUp() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(false).build();
        var props = new RateFmProperties(
                new RateFmProperties.Jwt("x".repeat(32), Duration.ofDays(1)),
                new RateFmProperties.MusicBrainz(BASE, "rate.fm-test/1.0 ( test )", Duration.ZERO),
                new RateFmProperties.Cors(List.of()));
        client = new MusicBrainzClient(builder, props);
    }

    @Test
    void searchBuildsLuceneQueryAndParsesHyphenatedFields() {
        server.expect(r -> assertThat(r.getURI().toString()).startsWith(BASE + "/release-group?"))
                .andExpect(r -> assertThat(r.getURI().getQuery())
                        .contains("query=releasegroup:(OK Computer \\(Deluxe\\)) AND artist:(Radiohead)"))
                .andExpect(header("User-Agent", "rate.fm-test/1.0 ( test )"))
                .andRespond(withSuccess("""
                        {"release-groups":[{"id":"%s","title":"OK Computer","primary-type":"Album",
                          "first-release-date":"1997-05-21","score":100,
                          "artist-credit":[{"name":"Radiohead","joinphrase":" & ","artist":{"id":"a"}},
                                           {"name":"Friends","artist":{"id":"b"}}]}]}
                        """.formatted(RG), MediaType.APPLICATION_JSON));

        var results = client.searchReleaseGroups("OK Computer (Deluxe)", "Radiohead", 20);

        assertThat(results).hasSize(1);
        var rg = results.get(0);
        assertThat(rg.primaryType()).isEqualTo("Album");
        assertThat(rg.firstReleaseDate()).isEqualTo("1997-05-21");
        assertThat(rg.artistCreditText()).isEqualTo("Radiohead & Friends");
        server.verify();
    }

    @Test
    void canonicalReleaseIsEarliestDatedOfficial() {
        server.expect(requestTo(BASE + "/release?release-group=" + RG + "&limit=100&fmt=json&status=official"))
                .andRespond(withSuccess("""
                        {"releases":[
                          {"id":"00000000-0000-0000-0000-000000000003","date":""},
                          {"id":"00000000-0000-0000-0000-000000000002","date":"1997-06-16"},
                          {"id":"00000000-0000-0000-0000-000000000001","date":"1997-05-21"}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.findCanonicalRelease(RG)).get()
                .extracting(MbModels.Release::id).isEqualTo("00000000-0000-0000-0000-000000000001");
    }

    @Test
    void canonicalReleaseFallsBackToNonOfficial() {
        server.expect(requestTo(BASE + "/release?release-group=" + RG + "&limit=100&fmt=json&status=official"))
                .andRespond(withSuccess("{\"releases\":[]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/release?release-group=" + RG + "&limit=100&fmt=json"))
                .andRespond(withSuccess("{\"releases\":[{\"id\":\"00000000-0000-0000-0000-000000000009\"}]}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.findCanonicalRelease(RG)).isPresent();
    }

    @Test
    void missingReleaseGroupIsEmpty() {
        server.expect(requestTo(BASE + "/release-group/" + RG + "?inc=artist-credits&fmt=json"))
                .andRespond(withResourceNotFound());
        assertThat(client.getReleaseGroup(RG)).isEmpty();
    }

    @Test
    void retriesWhenMusicBrainzIsBusy() {
        String url = BASE + "/release-group/" + RG + "?inc=artist-credits&fmt=json";
        server.expect(times(2), requestTo(url))
                .andRespond(withStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(url)).andRespond(withSuccess(
                "{\"id\":\"" + RG + "\",\"title\":\"OK Computer\"}", MediaType.APPLICATION_JSON));

        assertThat(client.getReleaseGroup(RG)).get().extracting(MbModels.ReleaseGroup::title).isEqualTo("OK Computer");
        server.verify();
    }

    @Test
    void givesUpWith503AfterRepeatedBusy() {
        server.expect(times(4), requestTo(BASE + "/release-group/" + RG + "?inc=artist-credits&fmt=json"))
                .andRespond(withStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> client.getReleaseGroup(RG))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("503");
    }

    @Test
    void serverErrorBecomesBadGateway() {
        server.expect(requestTo(BASE + "/release-group/" + RG + "?inc=artist-credits&fmt=json"))
                .andRespond(withServerError());
        assertThatThrownBy(() -> client.getReleaseGroup(RG))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("502");
    }
}
