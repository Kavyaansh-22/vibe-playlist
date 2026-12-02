package dev.vibeplaylist.spotify;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import dev.vibeplaylist.TestcontainersConfiguration;

/** The off switch, and the limits on the login address. */
@SpringBootTest(properties = {"spotify.enabled=false", "spotify.after-login=/api/me",
        "limits.requests-per-minute=5", "limits.generate-per-minute=1"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SpotifyOffApiTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SpotifyClient spotify;

    @Test
    void switchedOffMeansLimitedBetaEverywhere() throws Exception {
        mvc.perform(get("/auth/spotify/login").with(r -> { r.setRemoteAddr("10.8.0.1"); return r; }))
                .andExpect(header().string("Location", "/api/me?spotify=limited-beta"));
        mvc.perform(get("/auth/spotify/callback?code=good&state=x").with(r -> { r.setRemoteAddr("10.8.0.1"); return r; }))
                .andExpect(header().string("Location", "/api/me?spotify=limited-beta"));
        mvc.perform(post("/api/playlists/whatever/export/spotify").with(r -> { r.setRemoteAddr("10.8.0.1"); return r; }))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Spotify export is in limited beta."));
        mvc.perform(get("/api/me").with(r -> { r.setRemoteAddr("10.8.0.1"); return r; }))
                .andExpect(jsonPath("$.spotifyExport").value(false));
        verify(spotify, never()).exchange(any());
    }

    @Test
    void loginAddressIsRateLimited() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/auth/spotify/login").with(r -> { r.setRemoteAddr("10.8.0.2"); return r; })).andExpect(status().isFound());
        }
        mvc.perform(get("/auth/spotify/login").with(r -> { r.setRemoteAddr("10.8.0.2"); return r; })).andExpect(status().isTooManyRequests());
    }

    @Test
    void exportCountsTowardTheTightLimit() throws Exception {
        mvc.perform(post("/api/playlists/x/export/spotify").with(r -> { r.setRemoteAddr("10.8.0.3"); return r; })).andExpect(status().isForbidden());
        mvc.perform(post("/api/playlists/x/export/spotify").with(r -> { r.setRemoteAddr("10.8.0.3"); return r; })).andExpect(status().isTooManyRequests());
    }
}
