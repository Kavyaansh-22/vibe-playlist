package dev.vibeplaylist.playlist;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import dev.vibeplaylist.TestcontainersConfiguration;

/** The public "playlists made" number on the home page. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StatsApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PlaylistRepository playlists;

    private int count() throws Exception {
        return JsonPath.read(mvc.perform(get("/api/stats")).andReturn().getResponse().getContentAsString(), "$.playlists");
    }

    @Test
    void everyNewPlaylistAddsOne() throws Exception {
        int before = count();
        playlists.save(new Playlist("stAts001", "rain", "Rain", "Chai", List.of(new Track("Tum Se Hi", "Mohit")),
                PlaylistSource.LLM, "guest", Device.MOBILE));
        playlists.save(new Playlist("stAts002", "gym", "Lift", "Go", List.of(new Track("Zinda", "Siddharth")),
                PlaylistSource.FALLBACK, "guest", Device.DESKTOP));

        mvc.perform(get("/api/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playlists").value(before + 2));
    }

    @Test
    void edgeCachesItForAMinute() throws Exception { // the home page asks on every visit; Java should not count each time
        mvc.perform(get("/api/stats"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("max-age=60"), org.hamcrest.Matchers.containsString("public"))));
    }
}
