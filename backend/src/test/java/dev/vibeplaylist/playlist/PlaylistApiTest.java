package dev.vibeplaylist.playlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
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

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import dev.vibeplaylist.TestcontainersConfiguration;
import dev.vibeplaylist.llm.GeneratedPlaylist;
import dev.vibeplaylist.llm.LlmException;
import dev.vibeplaylist.llm.PlaylistGenerator;
import dev.vibeplaylist.song.SongChecker;

/** Full HTTP → service → Postgres round trip. Only the LLM (external, paid, slow) is faked. */
@SpringBootTest(properties = {"limits.generate-per-minute=1000", "limits.requests-per-minute=1000"}) // limits tested in LimitsApiTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class PlaylistApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PlaylistRepository repository;

    @MockitoBean
    private PlaylistGenerator generator;

    /** Would call Apple; by default every song checks out. */
    @MockitoBean
    private SongChecker songs;

    @BeforeEach
    void everySongExists() {
        when(songs.dropMissing(anyList())).thenAnswer(call -> call.getArgument(0));
    }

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
        when(generator.generate(eq("rainy Pune evening chai"), anySet())).thenReturn(tenSongs());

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
                .andExpect(jsonPath("$.source").value("LLM"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void playlistRemembersWhetherItWasMadeOnAPhone() throws Exception {
        when(generator.generate(eq("gym"), anySet())).thenReturn(tenSongs());

        String location = mvc.perform(post("/api/playlists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("User-Agent", "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148 Safari/604.1")
                        .content(moodBody("gym")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        String slug = location.substring(location.lastIndexOf('/') + 1);
        assertThat(repository.findBySlug(slug).orElseThrow().getDevice()).isEqualTo(Device.MOBILE);
    }

    @Test
    void blankMoodIsRejectedBeforeCallingTheLlm() throws Exception {
        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(moodBody("   ")))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.errors[0].field").value("mood"))
                .andExpect(jsonPath("$.errors[0].message").value("Tell us your mood"));

        verify(generator, never()).generate(anyString(), anySet());
    }

    @Test
    void malformedJsonIs400ProblemJson() throws Exception {
        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content("{\"mood\": "))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"));
    }

    @Test
    void wrongMethodIs405ProblemJson() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/playlists/abcdefgh"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Content-Type", "application/problem+json"));
    }

    @Test
    void unexpectedErrorIs500WithoutLeakingInternals() throws Exception {
        when(generator.generate(anyString(), anySet())).thenThrow(new IllegalStateException("connection to db-host:5432 refused"));

        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(moodBody("chill")))
                .andExpect(status().isInternalServerError())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("db-host"))));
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
    void llmFailureStillGivesAShareableFallbackPlaylist() throws Exception {
        when(generator.generate(anyString(), anySet())).thenThrow(new LlmException("Gemini returned HTTP 503", true));
        long before = repository.count();

        String location = mvc.perform(post("/api/playlists")
                        .contentType(MediaType.APPLICATION_JSON).content(moodBody("exam ke pehle wali raat")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("FALLBACK"))
                .andExpect(jsonPath("$.name").value("Deep Focus"))
                .andExpect(jsonPath("$.mood").value("exam ke pehle wali raat"))
                .andReturn().getResponse().getHeader("Location");

        assertThat(repository.count()).isEqualTo(before + 1);
        mvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("FALLBACK"));
    }

    private static String body(String mood, String languagesJson) {
        return "{\"mood\":\"" + mood + "\",\"languages\":" + languagesJson + "}";
    }

    @Test
    void chosenLanguagesReachTheGenerator() throws Exception {
        when(generator.generate(anyString(), anySet())).thenReturn(tenSongs());

        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON)
                        .content(body("language test both", "[\"ENGLISH\",\"HINDI\"]")))
                .andExpect(status().isCreated());

        verify(generator).generate("language test both", Set.of(SongLanguage.HINDI, SongLanguage.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[]"})
    void noLanguageMeansAnyLanguage(String languagesJson) throws Exception {
        when(generator.generate(anyString(), anySet())).thenReturn(tenSongs());
        String mood = "language test none " + languagesJson.length();

        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(body(mood, languagesJson)))
                .andExpect(status().isCreated());

        verify(generator).generate(mood, Set.of());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[\"KLINGON\"]", "[null]", "\"HINDI\""})
    void badLanguageIs400AndNeverReachesTheLlm(String languagesJson) throws Exception {
        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(body("x", languagesJson)))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"));

        verify(generator, never()).generate(anyString(), anySet());
    }

    @Test
    void sameMoodInAnotherLanguageIsNotServedFromTheCache() throws Exception {
        when(generator.generate(anyString(), anySet())).thenReturn(tenSongs());

        for (String languages : new String[] {"[\"HINDI\"]", "[\"ENGLISH\"]", "[\"HINDI\"]"}) {
            mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON)
                    .content(body("language cache test", languages))).andExpect(status().isCreated());
        }

        verify(generator, times(1)).generate("language cache test", Set.of(SongLanguage.HINDI)); // third call was a hit
        verify(generator, times(1)).generate("language cache test", Set.of(SongLanguage.ENGLISH));
    }

    @Test
    void fallbackRespectsTheLanguage() throws Exception {
        when(generator.generate(anyString(), anySet())).thenThrow(new LlmException("Gemini returned HTTP 503", true));

        mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(body("rainy fallback", "[\"ENGLISH\"]")))
                .andExpect(jsonPath("$.source").value("FALLBACK"))
                .andExpect(jsonPath("$.tracks[*].title").value(org.hamcrest.Matchers.hasItem("Riptide")))
                .andExpect(jsonPath("$.tracks[*].title").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("Tum Se Hi"))));
    }

    private org.springframework.test.web.servlet.ResultActions ask(String mood) throws Exception {
        return mvc.perform(post("/api/playlists").contentType(MediaType.APPLICATION_JSON).content(moodBody(mood)));
    }

    @Test
    void cachedSongLaterFoundToBeFakeIsDroppedForGood() throws Exception {
        when(generator.generate(anyString(), anySet())).thenReturn(tenSongs());
        ask("recheck drop").andExpect(jsonPath("$.tracks.length()").value(10));
        List<Track> nine = tenSongs().tracks().subList(1, 10);

        when(songs.dropMissing(tenSongs().tracks())).thenReturn(nine);
        ask("recheck drop")
                .andExpect(jsonPath("$.tracks.length()").value(9))
                .andExpect(jsonPath("$.tracks[0].title").value("Song 2"));

        ask("recheck drop").andExpect(jsonPath("$.tracks.length()").value(9));
        verify(songs, times(1)).dropMissing(nine); // the third request started from the trimmed copy
        verify(generator, times(1)).generate(anyString(), anySet());
    }

    @Test
    void cachedPlaylistWithTooFewRealSongsIsMadeAgain() throws Exception {
        when(generator.generate(anyString(), anySet())).thenReturn(tenSongs());
        ask("recheck too few").andExpect(status().isCreated());

        when(songs.dropMissing(tenSongs().tracks())).thenReturn(tenSongs().tracks().subList(3, 10)); // 7 left, minimum is 8
        ask("recheck too few").andExpect(jsonPath("$.tracks.length()").value(10));

        verify(generator, times(2)).generate(anyString(), anySet());
    }
}
