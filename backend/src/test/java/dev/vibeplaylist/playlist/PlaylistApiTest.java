package dev.vibeplaylist.playlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import dev.vibeplaylist.llm.GeneratedPlaylist;
import dev.vibeplaylist.llm.LlmException;
import dev.vibeplaylist.llm.PlaylistGenerator;

/** Full HTTP → service → Postgres round trip. Only the LLM (external, paid, slow) is faked. */
@SpringBootTest
@AutoConfigureMockMvc
class PlaylistApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PlaylistRepository repository;

    @MockitoBean
    private PlaylistGenerator generator;

    private static GeneratedPlaylist tenSongs() {
        List<Track> tracks = IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new Track("Song " + i, "Artist " + i))
                .toList();
        return new GeneratedPlaylist("Monsoon Chai", "Rain on the window, chai in hand.", tracks);
    }

    private static String moodBody(String mood) {
        return "{\"mood\":\"" + mood + "\"}";
    }

    @Test
    void createdPlaylistCanBeFetchedByItsShareLink() throws Exception {
        when(generator.generate("rainy Pune evening chai")).thenReturn(tenSongs());

        String location = mvc.perform(post("/api/playlists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(moodBody("  rainy Pune evening chai  ")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern("/api/playlists/[A-Za-z0-9]{8}")))
                .andExpect(jsonPath("$.name").value("Monsoon Chai"))
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value(location.substring(location.lastIndexOf('/') + 1)))
                .andExpect(jsonPath("$.mood").value("rainy Pune evening chai"))
                .andExpect(jsonPath("$.description").value("Rain on the window, chai in hand."))
                .andExpect(jsonPath("$.tracks.length()").value(10))
                .andExpect(jsonPath("$.tracks[0].title").value("Song 1"))
                .andExpect(jsonPath("$.tracks[9].artist").value("Artist 10"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void blankMoodIsRejectedBeforeCallingTheLlm() throws Exception {
        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(moodBody("   ")))
                .andExpect(status().isBadRequest());

        verify(generator, never()).generate(anyString());
    }

    @Test
    void overlongMoodIsRejected() throws Exception {
        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(moodBody("a".repeat(201))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownSlugReturns404ProblemJson() throws Exception {
        mvc.perform(get("/api/playlists/doesNotX"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void llmFailureReturns502AndSavesNothing() throws Exception {
        when(generator.generate(anyString())).thenThrow(new LlmException("Gemini stopped early: MAX_TOKENS"));
        long before = repository.count();

        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(moodBody("exam ke pehle wali raat")))
                .andExpect(status().isBadGateway())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("MAX_TOKENS"))));

        assertThat(repository.count()).isEqualTo(before);
    }
}
