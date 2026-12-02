package dev.vibeplaylist.cache;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.vibeplaylist.TestcontainersConfiguration;
import dev.vibeplaylist.llm.GeneratedPlaylist;
import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.ratelimit.MutableClock;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PlaylistCacheTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private JsonMapper json;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-02T10:00:00Z"));

    private PlaylistCache cache() {
        return new PlaylistCache(jdbc, json, clock, Duration.ofDays(7));
    }

    /** Tests share one database, so each uses a mood nobody else has. */
    private static String uniqueMood() {
        return "mood " + UUID.randomUUID();
    }

    private static GeneratedPlaylist playlist(String name) {
        return new GeneratedPlaylist(name, "बारिश \"quotes\" 🔥", List.of(
                new Track("First", "A"), new Track("Second", "B"), new Track("Third", "C")));
    }

    @Test
    void storedPlaylistComesBackUnchangedForTheSameMood() {
        String mood = uniqueMood();
        cache().put(mood, Set.of(), playlist("Monsoon"));

        assertThat(cache().find("  " + mood.toUpperCase() + "!! ", Set.of())).contains(playlist("Monsoon"));
    }

    @Test
    void unknownMoodIsAMiss() {
        assertThat(cache().find(uniqueMood(), Set.of())).isEmpty();
    }

    @Test
    void entryExpiresAfterItsTimeToLive() {
        String mood = uniqueMood();
        PlaylistCache cache = cache();
        cache.put(mood, Set.of(), playlist("Old"));

        clock.advance(Duration.ofDays(7).minusSeconds(1));
        assertThat(cache.find(mood, Set.of())).isPresent();

        clock.advance(Duration.ofSeconds(1));
        assertThat(cache.find(mood, Set.of())).isEmpty();
    }

    @Test
    void storingAgainReplacesTheEntryAndRestartsItsLife() {
        String mood = uniqueMood();
        PlaylistCache cache = cache();
        cache.put(mood, Set.of(), playlist("Old"));
        clock.advance(Duration.ofDays(8));

        cache.put(mood, Set.of(), playlist("New"));

        assertThat(cache.find(mood, Set.of())).contains(playlist("New"));
    }
}
