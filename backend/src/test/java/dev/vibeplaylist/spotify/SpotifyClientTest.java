package dev.vibeplaylist.spotify;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.spotify.SpotifyException.Reason;

class SpotifyClientTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final Track SONG = new Track("Tum Se Hi", "Mohit Chauhan");

    private MockRestServiceServer server;
    private SpotifyClient spotify;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        spotify = new SpotifyClient(builder.build(), new SpotifyProperties(true, "the-id", "the-secret",
                "http://127.0.0.1:8080/auth/spotify/callback", "/api/me"), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static org.springframework.test.web.client.response.DefaultResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }

    private Reason reasonOf(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        return catchThrowableOfType(SpotifyException.class, call).getReason();
    }

    @Test
    void loginUrlCarriesTheStateAndAsksOnlyForPrivatePlaylists() {
        String url = spotify.authorizeUrl("st&te");

        MultiValueMap<String, String> params = UriComponentsBuilder.fromUriString(url).build().getQueryParams();
        assertThat(url).startsWith("https://accounts.spotify.com/authorize?").doesNotContain("the-secret");
        assertThat(params.toSingleValueMap()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "client_id", "the-id", "response_type", "code", "state", "st%26te",
                "scope", "playlist-modify-private",
                "redirect_uri", "http%3A%2F%2F127.0.0.1%3A8080%2Fauth%2Fspotify%2Fcallback"));
    }

    @Test
    void codeIsExchangedForTokens() {
        server.expect(requestTo("https://accounts.spotify.com/api/token")).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Basic dGhlLWlkOnRoZS1zZWNyZXQ=")) // the-id:the-secret
                .andExpect(content().formDataContains(Map.of("grant_type", "authorization_code", "code", "c0de",
                        "redirect_uri", "http://127.0.0.1:8080/auth/spotify/callback")))
                .andRespond(json("""
                        {"access_token":"acc","token_type":"Bearer","scope":"playlist-modify-private","expires_in":3600,"refresh_token":"ref"}
                        """));

        SpotifyTokens tokens = spotify.exchange("c0de");

        assertThat(tokens.accessToken()).isEqualTo("acc");
        assertThat(tokens.refreshToken()).isEqualTo("ref");
        assertThat(tokens.expiresAt()).isEqualTo(NOW.plusSeconds(3600));
    }

    @Test
    void refreshKeepsTheOldRefreshTokenUnlessSpotifySendsANewOne() {
        server.expect(content().formDataContains(Map.of("grant_type", "refresh_token", "refresh_token", "old")))
                .andRespond(json("{\"access_token\":\"a1\",\"token_type\":\"Bearer\",\"expires_in\":3600}"));
        server.expect(anything())
                .andRespond(json("{\"access_token\":\"a2\",\"token_type\":\"Bearer\",\"expires_in\":3600,\"refresh_token\":\"new\"}"));

        assertThat(spotify.refresh("old").refreshToken()).isEqualTo("old");
        assertThat(spotify.refresh("old").refreshToken()).isEqualTo("new");
    }

    @Test
    void expiredLoginMeansLogInAgain() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_grant\",\"error_description\":\"Refresh token revoked\"}"));

        assertThat(reasonOf(() -> spotify.refresh("old"))).isEqualTo(Reason.LOGIN_NEEDED);
    }

    @Test
    void ourOwnWrongSecretIsNotTheUsersFault() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_client\",\"error_description\":\"Invalid client secret\"}"));

        assertThat(reasonOf(() -> spotify.exchange("c0de"))).isEqualTo(Reason.UNAVAILABLE);
    }

    @Test
    void profileUsesTheAccountId() {
        server.expect(requestTo("https://api.spotify.com/v1/me")).andExpect(header("Authorization", "Bearer acc"))
                .andRespond(json("{\"id\":\"old-id\",\"account_id\":\"acct\",\"display_name\":null,\"type\":\"user\"}"));

        assertThat(spotify.profile("acc")).isEqualTo(new SpotifyClient.Profile("acct", null));
    }

    @Test
    void profileWithoutAnAccountIdIsRefused() {
        server.expect(anything()).andRespond(json("{\"display_name\":\"K\"}"));

        assertThat(reasonOf(() -> spotify.profile("acc"))).isEqualTo(Reason.UNAVAILABLE);
    }

    @Test
    void findsTheSongThatReallyMatches() {
        server.expect(requestTo("https://api.spotify.com/v1/search?q=Tum%20Se%20Hi%20Mohit%20Chauhan&type=track&limit=10"))
                .andRespond(json("""
                        {"tracks":{"items":[
                          {"name":"Tum Se Hi","uri":"spotify:track:wrong","artists":[{"name":"Karaoke Crew"}]},
                          {"name":"Tum Se Hi (From \\"Jab We Met\\")","uri":"spotify:track:right","artists":[{"name":"Pritam"},{"name":"Mohit Chauhan"}]}]}}
                        """));

        assertThat(spotify.findTrack("acc", SONG)).contains("spotify:track:right");
    }

    @Test
    void songTextCannotAddSearchParameters() {
        server.expect(queryParam("q", "a%26limit%3D1%20R%26B")).andExpect(queryParam("limit", "10"))
                .andRespond(json("{\"tracks\":{\"items\":[]}}"));

        assertThat(spotify.findTrack("acc", new Track("a&limit=1", "R&B"))).isEmpty();
        server.verify();
    }

    @Test
    void createsAPrivatePlaylist() {
        server.expect(requestTo("https://api.spotify.com/v1/me/playlists")).andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"name\":\"Monsoon\",\"description\":\"Chai\",\"public\":false}"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"id\":\"p1\",\"external_urls\":{\"spotify\":\"https://open.spotify.com/playlist/p1\"}}"));

        assertThat(spotify.createPlaylist("acc", "Monsoon", "Chai"))
                .isEqualTo(new SpotifyClient.CreatedPlaylist("p1", "https://open.spotify.com/playlist/p1"));
    }

    @Test
    void addsTheSongsInOrder() {
        server.expect(requestTo("https://api.spotify.com/v1/playlists/p1/items")).andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"uris\":[\"spotify:track:a\",\"spotify:track:b\"]}"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("{\"snapshot_id\":\"s\"}"));

        spotify.addTracks("acc", "p1", List.of("spotify:track:a", "spotify:track:b"));
        server.verify();
    }

    @Test
    void refusedTokenMeansLogInAgain() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThat(reasonOf(() -> spotify.profile("acc"))).isEqualTo(Reason.LOGIN_NEEDED);
    }

    @Test
    void userOutsideTheAllowlistIsLimitedBeta() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThat(reasonOf(() -> spotify.profile("acc"))).isEqualTo(Reason.LIMITED_BETA);
    }

    @Test
    void spotifysRetryAfterIsPassedOn() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "17"));

        SpotifyException e = catchThrowableOfType(SpotifyException.class, () -> spotify.findTrack("acc", SONG));
        assertThat(e.getReason()).isEqualTo(Reason.RATE_LIMITED);
        assertThat(e.getRetryAfter()).isEqualTo(Duration.ofSeconds(17));
    }

    @Test
    void missingOrOddRetryAfterFallsBackTo30Seconds() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "soon"));

        for (int i = 0; i < 2; i++) {
            SpotifyException e = catchThrowableOfType(SpotifyException.class, () -> spotify.findTrack("acc", SONG));
            assertThat(e.getRetryAfter()).isEqualTo(Duration.ofSeconds(30));
        }
    }

    @Test
    void outageAndNonsenseAreUnavailable() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        server.expect(anything()).andRespond(withException(new IOException("timed out")));
        server.expect(anything()).andRespond(withSuccess("<html>busy</html>", MediaType.TEXT_HTML));
        server.expect(anything()).andRespond(json("{}"));

        for (int i = 0; i < 4; i++) {
            assertThat(reasonOf(() -> spotify.findTrack("acc", SONG))).isEqualTo(Reason.UNAVAILABLE);
        }
    }

    @Test
    void secretsDoNotShowUpWhenPrinted() {
        assertThat(new SpotifyTokens("acc", "ref", NOW).toString()).doesNotContain("acc").doesNotContain("ref");
        assertThat(new SpotifyProperties(true, "id", "the-secret", "http://x", "/").toString()).doesNotContain("the-secret");
    }

    @Test
    void switchedOnWithoutKeysFailsAtStartup() {
        assertThatThrownBy(() -> new SpotifyProperties(true, "", "s", "http://x", "/")).hasMessageContaining("SPOTIFY_CLIENT_ID");
        assertThatThrownBy(() -> new SpotifyProperties(true, "id", " ", "http://x", "/")).hasMessageContaining("SPOTIFY_CLIENT_SECRET");
        assertThat(new SpotifyProperties(false, "", "", "http://x", "/").enabled()).isFalse();
    }
}
