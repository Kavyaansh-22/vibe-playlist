package dev.vibeplaylist.spotify;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import dev.vibeplaylist.TestcontainersConfiguration;
import dev.vibeplaylist.playlist.Device;
import dev.vibeplaylist.playlist.Playlist;
import dev.vibeplaylist.playlist.PlaylistRepository;
import dev.vibeplaylist.playlist.PlaylistSource;
import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.spotify.SpotifyException.Reason;
import jakarta.servlet.http.Cookie;

/** Login, my playlists and export through real HTTP and Postgres. Only Spotify is faked. */
@SpringBootTest(properties = {"spotify.enabled=true", "spotify.client-id=id", "spotify.client-secret=secret",
        "spotify.after-login=/api/me", "limits.generate-per-minute=1000", "limits.requests-per-minute=1000"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SpotifyApiTest {

    private static final Track FIRST = new Track("Tum Se Hi", "Mohit Chauhan");
    private static final Track SECOND = new Track("Holocene", "Bon Iver");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PlaylistRepository playlists;

    @MockitoBean
    private SpotifyClient spotify;

    private final String guestId = UUID.randomUUID().toString();
    private final String account = "acct-" + UUID.randomUUID();
    private final MockHttpSession session = new MockHttpSession();

    @BeforeEach
    void setUp() {
        when(spotify.authorizeUrl(anyString())).thenAnswer(c -> "https://accounts.spotify.com/authorize?state=" + c.getArgument(0));
        when(spotify.exchange("good")).thenReturn(new SpotifyTokens("acc", "ref", Instant.now().plusSeconds(3600)));
        when(spotify.profile("acc")).thenReturn(new SpotifyClient.Profile(account, "Kavya"));
        when(spotify.findTrack(any(), eq(FIRST))).thenReturn(Optional.of("spotify:track:a"));
        when(spotify.findTrack(any(), eq(SECOND))).thenReturn(Optional.of("spotify:track:b"));
        when(spotify.createPlaylist(any(), any(), any()))
                .thenReturn(new SpotifyClient.CreatedPlaylist("p1", "https://open.spotify.com/playlist/p1"));
    }

    private Cookie guest(String id) {
        return new Cookie("vp_guest", id);
    }

    /** Starts a login and returns the state Spotify would send back. */
    private String startLogin(MockHttpSession in) throws Exception {
        String url = mvc.perform(get("/auth/spotify/login").session(in).cookie(guest(guestId)))
                .andExpect(status().isFound()).andReturn().getResponse().getHeader("Location");
        return url.substring(url.indexOf("state=") + 6);
    }

    private ResultActions callback(MockHttpSession in, String guest, String code, String state) throws Exception {
        return mvc.perform(get("/auth/spotify/callback").session(in).cookie(guest(guest))
                .queryParam("code", code).queryParam("state", state));
    }

    private void logIn(MockHttpSession in, String guest) throws Exception {
        callback(in, guest, "good", startLogin(in))
                .andExpect(status().isFound()).andExpect(header().string("Location", "/api/me?spotify=connected"));
    }

    private void logIn() throws Exception {
        logIn(session, guestId);
    }

    private ResultActions me(MockHttpSession in) throws Exception {
        return mvc.perform(get("/api/me").session(in).cookie(guest(guestId)));
    }

    private ResultActions export(String slug) throws Exception {
        return mvc.perform(post("/api/playlists/" + slug + "/export/spotify").session(session).cookie(guest(guestId)));
    }

    private String saved(String owner, String name) {
        String slug = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return playlists.save(new Playlist(slug, "rain", name, "Chai", List.of(FIRST, SECOND), PlaylistSource.LLM, owner, Device.DESKTOP)).getSlug();
    }

    @Test
    void loggingInShowsTheNameAndChangesTheSessionId() throws Exception {
        String before = session.getId();
        me(session).andExpect(jsonPath("$.loggedIn").value(false)).andExpect(jsonPath("$.spotifyExport").value(true));

        logIn();

        me(session).andExpect(jsonPath("$.loggedIn").value(true)).andExpect(jsonPath("$.displayName").value("Kavya"));
        assertThat(session.getId()).isNotEqualTo(before); // a session ID planted before login is worthless afterwards
    }

    @Test
    void stateFromAnotherSessionIsRefused() throws Exception {
        String attackersState = startLogin(new MockHttpSession());
        startLogin(session);

        callback(session, guestId, "good", attackersState).andExpect(header().string("Location", "/api/me?spotify=error"));
        me(session).andExpect(jsonPath("$.loggedIn").value(false));
        verify(spotify, never()).exchange(any());
    }

    @Test
    void callbackWithoutEverStartingALoginIsRefused() throws Exception {
        callback(session, guestId, "good", "x").andExpect(header().string("Location", "/api/me?spotify=error"));
        mvc.perform(get("/auth/spotify/callback").session(session)).andExpect(header().string("Location", "/api/me?spotify=error"));
        verify(spotify, never()).exchange(any());
    }

    @Test
    void stateWorksOnlyOnce() throws Exception {
        String state = startLogin(session);
        callback(session, guestId, "good", state);

        callback(session, guestId, "good", state).andExpect(header().string("Location", "/api/me?spotify=error"));
        verify(spotify, times(1)).exchange(any());
    }

    @Test
    void sayingNoAtSpotifyIsNotAnError() throws Exception {
        mvc.perform(get("/auth/spotify/callback").session(session)
                        .queryParam("error", "access_denied").queryParam("state", startLogin(session)))
                .andExpect(header().string("Location", "/api/me?spotify=cancelled"));
        me(session).andExpect(jsonPath("$.loggedIn").value(false));
    }

    @Test
    void personOutsideTheAllowlistIsToldAboutTheBeta() throws Exception {
        when(spotify.profile("acc")).thenThrow(new SpotifyException(Reason.LIMITED_BETA));

        callback(session, guestId, "good", startLogin(session)).andExpect(header().string("Location", "/api/me?spotify=limited-beta"));
        me(session).andExpect(jsonPath("$.loggedIn").value(false));
    }

    @Test
    void spotifyDownDuringLoginIsAnError() throws Exception {
        when(spotify.exchange("good")).thenThrow(new SpotifyException(Reason.UNAVAILABLE));

        callback(session, guestId, "good", startLogin(session)).andExpect(header().string("Location", "/api/me?spotify=error"));
    }

    @Test
    void loggingOutForgetsTheLogin() throws Exception {
        logIn();

        mvc.perform(post("/auth/logout").session(session)).andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void myPlaylistsAreOnlyMineNewestFirst() throws Exception {
        saved(guestId, "Older");
        saved(guestId, "Newer");
        saved(UUID.randomUUID().toString(), "Someone else's");

        mvc.perform(get("/api/me/playlists").cookie(guest(guestId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Newer"))
                .andExpect(jsonPath("$[1].name").value("Older"))
                .andExpect(jsonPath("$[0].slug").isNotEmpty())
                .andExpect(jsonPath("$[0].guestId").doesNotExist());
    }

    @Test
    void loginBringsMyPlaylistsFromMyOtherDevice() throws Exception {
        String phone = UUID.randomUUID().toString();
        saved(phone, "From my phone");
        logIn(new MockHttpSession(), phone);

        mvc.perform(get("/api/me/playlists").session(session).cookie(guest(guestId))).andExpect(jsonPath("$.length()").value(0));
        logIn();
        saved(phone, "Made later on my phone");

        mvc.perform(get("/api/me/playlists").session(session).cookie(guest(guestId)))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Made later on my phone"));
    }

    @Test
    void exportMakesAPlaylistWithTheSongsInOrder() throws Exception {
        logIn();

        export(saved(null, "Monsoon")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("https://open.spotify.com/playlist/p1"))
                .andExpect(jsonPath("$.added").value(2))
                .andExpect(jsonPath("$.notFound.length()").value(0));

        verify(spotify).createPlaylist("acc", "Monsoon", "Chai");
        verify(spotify).addTracks("acc", "p1", List.of("spotify:track:a", "spotify:track:b"));
    }

    @Test
    void songsSpotifyDoesNotHaveAreListed() throws Exception {
        when(spotify.findTrack(any(), eq(SECOND))).thenReturn(Optional.empty());
        logIn();

        export(saved(null, "Monsoon")).andExpect(jsonPath("$.added").value(1))
                .andExpect(jsonPath("$.notFound[0].title").value("Holocene"));
    }

    @Test
    void noSongsFoundMakesNoEmptyPlaylist() throws Exception {
        when(spotify.findTrack(any(), any())).thenReturn(Optional.empty());
        logIn();

        export(saved(null, "Monsoon")).andExpect(status().isConflict());
        verify(spotify, never()).createPlaylist(any(), any(), any());
    }

    @Test
    void exportNeedsALogin() throws Exception {
        export(saved(null, "Monsoon")).andExpect(status().isUnauthorized())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Spotify login needed"));
    }

    @Test
    void exportOfAnUnknownPlaylistIs404() throws Exception {
        logIn();
        export("doesNotX").andExpect(status().isNotFound());
    }

    @Test
    void almostExpiredTokenIsRefreshedFirst() throws Exception {
        when(spotify.exchange("good")).thenReturn(new SpotifyTokens("acc", "ref", Instant.now().plusSeconds(20)));
        when(spotify.refresh("ref")).thenReturn(new SpotifyTokens("acc2", "ref2", Instant.now().plusSeconds(3600)));
        logIn();
        String slug = saved(null, "Monsoon");

        export(slug).andExpect(status().isCreated());
        export(slug).andExpect(status().isCreated());

        verify(spotify, times(1)).refresh(any());
        verify(spotify, times(2)).createPlaylist("acc2", "Monsoon", "Chai");
    }

    @Test
    void loginSpotifyNoLongerAcceptsIsForgotten() throws Exception {
        logIn();
        when(spotify.findTrack(any(), any())).thenThrow(new SpotifyException(Reason.LOGIN_NEEDED));

        export(saved(null, "Monsoon")).andExpect(status().isUnauthorized());

        me(session).andExpect(jsonPath("$.loggedIn").value(false));
    }

    @Test
    void spotifys429ReachesTheClientWithItsWait() throws Exception {
        logIn();
        when(spotify.findTrack(any(), any())).thenThrow(SpotifyException.rateLimited(Duration.ofSeconds(17)));

        export(saved(null, "Monsoon")).andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "17"));
        me(session).andExpect(jsonPath("$.loggedIn").value(true));
    }

    @Test
    void otherSpotifyRefusalsHaveClearAnswers() throws Exception {
        logIn();
        String slug = saved(null, "Monsoon");
        when(spotify.findTrack(any(), any())).thenThrow(new SpotifyException(Reason.LIMITED_BETA))
                .thenThrow(new SpotifyException(Reason.UNAVAILABLE));

        export(slug).andExpect(status().isForbidden()).andExpect(jsonPath("$.detail").value("Spotify export is in limited beta."));
        export(slug).andExpect(status().isBadGateway());
    }

    @Test
    void everyLoginHasADifferentUnguessableState() throws Exception {
        ArgumentCaptor<String> states = ArgumentCaptor.forClass(String.class);
        startLogin(session);
        startLogin(session);

        verify(spotify, times(2)).authorizeUrl(states.capture());
        assertThat(states.getAllValues()).doesNotHaveDuplicates().allMatch(s -> s.length() >= 22); // 128+ bits
    }

    @Test
    void anyoneCanCopyThePlaylistAsText() throws Exception {
        mvc.perform(get("/api/playlists/" + saved(null, "Monsoon") + "/text"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/plain")))
                .andExpect(r -> assertThat(r.getResponse().getContentAsString())
                        .isEqualTo("Monsoon\n\n1. Tum Se Hi - Mohit Chauhan\n2. Holocene - Bon Iver\n"));
    }

    @Test
    void sharePageLinksEachSongToASpotifySearch() throws Exception {
        mvc.perform(get("/p/" + saved(null, "Monsoon")))
                .andExpect(r -> assertThat(r.getResponse().getContentAsString())
                        .contains("href=\"https://open.spotify.com/search/Tum%20Se%20Hi%20Mohit%20Chauhan\"")
                        .contains("rel=\"noopener noreferrer\""));
    }
}
