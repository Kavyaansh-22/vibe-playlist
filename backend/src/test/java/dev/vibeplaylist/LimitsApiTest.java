package dev.vibeplaylist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import dev.vibeplaylist.llm.GeneratedPlaylist;
import dev.vibeplaylist.llm.LlmException;
import dev.vibeplaylist.llm.PlaylistGenerator;
import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.song.SongChecker;
import jakarta.servlet.http.Cookie;

/** Rate limits and quotas through real HTTP, with the default limits (3/min per IP, 5/day per guest). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LimitsApiTest {

    private static final AtomicInteger NEXT_IP = new AtomicInteger(1);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PlaylistGenerator generator;

    /** Would call Apple; here every song checks out. */
    @MockitoBean
    private SongChecker songs;

    /** Rate-limiter state lives for the whole test class, so every test gets its own IP. */
    private String ip;

    @BeforeEach
    void setUp() {
        ip = "10.0.%d.%d".formatted(NEXT_IP.get() / 250, NEXT_IP.getAndIncrement() % 250);
        when(songs.dropMissing(anyList())).thenAnswer(call -> call.getArgument(0));
        List<Track> tracks = IntStream.rangeClosed(1, 10).mapToObj(i -> new Track("Song " + i, "Artist " + i)).toList();
        when(generator.generate(anyString(), anySet())).thenReturn(new GeneratedPlaylist("Name", "Desc", tracks));
    }

    private static Cookie guest() {
        return new Cookie("vp_guest", UUID.randomUUID().toString());
    }

    /** A mood nobody has used before, so the cache can't answer it. */
    private static String freshMood() {
        return "mood " + UUID.randomUUID();
    }

    private MockHttpServletRequestBuilder generate(Cookie guest, String fromIp) {
        return generate(guest, fromIp, freshMood());
    }

    private MockHttpServletRequestBuilder generate(Cookie guest, String fromIp, String mood) {
        return post("/api/playlists").cookie(guest).contentType(MediaType.APPLICATION_JSON)
                .content("{\"mood\":\"" + mood + "\"}")
                .with(r -> { r.setRemoteAddr(fromIp); return r; });
    }

    private MockHttpServletRequestBuilder quota(Cookie guest) {
        return get("/api/me/quota").cookie(guest).with(r -> { r.setRemoteAddr(ip); return r; });
    }

    @Test
    void newVisitorGetsACookieAndAFullQuota() throws Exception {
        mvc.perform(get("/api/me/quota").with(r -> { r.setRemoteAddr(ip); return r; }))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.startsWith("vp_guest=")))
                .andExpect(jsonPath("$.limit").value(5))
                .andExpect(jsonPath("$.used").value(0))
                .andExpect(jsonPath("$.remaining").value(5))
                .andExpect(jsonPath("$.resetsAt").isNotEmpty());
    }

    @Test
    void generatingAPlaylistUsesOneSlot() throws Exception {
        Cookie guest = guest();

        mvc.perform(generate(guest, ip)).andExpect(status().isCreated());

        mvc.perform(quota(guest))
                .andExpect(jsonPath("$.used").value(1))
                .andExpect(jsonPath("$.remaining").value(4));
    }

    @Test
    void sixthPlaylistOfTheDayIs429WithRetryAfter() throws Exception {
        Cookie guest = guest();
        for (int i = 0; i < 5; i++) {
            mvc.perform(generate(guest, ip + "-" + i)).andExpect(status().isCreated()); // fresh IP each: isolates the quota
        }

        mvc.perform(generate(guest, ip + "-6"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(header().string("Retry-After", org.hamcrest.Matchers.matchesPattern("[1-9][0-9]*")))
                .andExpect(jsonPath("$.title").value("Daily limit reached"))
                .andExpect(jsonPath("$.resetsAt").isNotEmpty());

        verify(generator, times(5)).generate(anyString(), anySet());
    }

    @Test
    void fourthGenerationInAMinuteFromOneIpIs429() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(generate(guest(), ip)).andExpect(status().isCreated()); // new guest each: isolates the rate limit
        }

        String retryAfter = mvc.perform(generate(guest(), ip))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Too many requests"))
                .andReturn().getResponse().getHeader("Retry-After");

        assertThat(Integer.parseInt(retryAfter)).isBetween(1, 60);
        verify(generator, times(3)).generate(anyString(), anySet());
    }

    @Test
    void fallbackPlaylistDoesNotCostQuota() throws Exception {
        when(generator.generate(anyString(), anySet())).thenThrow(new LlmException("Gemini returned HTTP 503", true));
        Cookie guest = guest();

        mvc.perform(generate(guest, ip))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("FALLBACK"));

        mvc.perform(quota(guest)).andExpect(jsonPath("$.used").value(0));
    }

    @Test
    void generalLimitCapsAllApiRequestsPerIp() throws Exception {
        for (int i = 0; i < 60; i++) {
            mvc.perform(get("/api/ping").with(r -> { r.setRemoteAddr(ip); return r; })).andExpect(status().isOk());
        }

        mvc.perform(get("/api/ping").with(r -> { r.setRemoteAddr(ip); return r; }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void sameMoodReusesTheResultUnderANewLinkWithoutChargingQuota() throws Exception {
        String mood = freshMood();
        Cookie second = guest();

        String firstLink = mvc.perform(generate(guest(), ip, mood))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        String secondLink = mvc.perform(generate(second, ip, mood.toUpperCase() + "!!"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mood").value(mood.toUpperCase() + "!!")) // their own wording is kept
                .andExpect(jsonPath("$.source").value("LLM"))
                .andExpect(jsonPath("$.tracks.length()").value(10))
                .andExpect(jsonPath("$.tracks[9].title").value("Song 10"))
                .andReturn().getResponse().getHeader("Location");

        assertThat(secondLink).isNotEqualTo(firstLink);
        verify(generator, times(1)).generate(anyString(), anySet());
        mvc.perform(quota(second)).andExpect(jsonPath("$.used").value(0));
    }

    @Test
    void guestWithNoQuotaLeftStillGetsACachedMood() throws Exception {
        String mood = freshMood();
        mvc.perform(generate(guest(), ip + "-other", mood)).andExpect(status().isCreated());
        Cookie guest = guest();
        for (int i = 0; i < 5; i++) {
            mvc.perform(generate(guest, ip + "-" + i)).andExpect(status().isCreated());
        }

        mvc.perform(generate(guest, ip, mood)).andExpect(status().isCreated());
    }

    @Test
    void fallbackPlaylistIsNotCached() throws Exception {
        String mood = freshMood();
        List<Track> tracks = List.of(new Track("Real", "Artist"));
        when(generator.generate(eq(mood), anySet()))
                .thenThrow(new LlmException("Gemini returned HTTP 503", true))
                .thenReturn(new GeneratedPlaylist("Recovered", "Desc", tracks));

        mvc.perform(generate(guest(), ip, mood)).andExpect(jsonPath("$.source").value("FALLBACK"));
        mvc.perform(generate(guest(), ip, mood))
                .andExpect(jsonPath("$.source").value("LLM"))
                .andExpect(jsonPath("$.name").value("Recovered"));
    }

    @Test
    void encodedUrlDoesNotDodgeTheGenerationLimit() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(generate(guest(), ip)).andExpect(status().isCreated());
        }

        mvc.perform(post(java.net.URI.create("/api/%70laylists")).cookie(guest()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mood\":\"" + freshMood() + "\"}").with(r -> { r.setRemoteAddr(ip); return r; }))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void generatingInARoomCountsTowardTheGenerationLimit() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(generate(guest(), ip)).andExpect(status().isCreated());
        }

        mvc.perform(post("/api/rooms/ZZZZZZ/generate").cookie(guest()).with(r -> { r.setRemoteAddr(ip); return r; }))
                .andExpect(status().isTooManyRequests());
    }

    /** Eight friends on one Wi-Fi share an IP and each poll every 3 seconds: 160 a minute. */
    @Test
    void pollingARoomHasItsOwnHigherLimit() throws Exception {
        for (int i = 0; i < 240; i++) {
            mvc.perform(get("/api/rooms/ZZZZZZ").with(r -> { r.setRemoteAddr(ip); return r; })).andExpect(status().isNotFound());
        }

        mvc.perform(get("/api/rooms/ZZZZZZ").with(r -> { r.setRemoteAddr(ip); return r; })).andExpect(status().isTooManyRequests());
        mvc.perform(quota(guest())).andExpect(status().isOk()); // other requests still have their own budget
    }
}
