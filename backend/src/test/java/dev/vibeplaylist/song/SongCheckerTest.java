package dev.vibeplaylist.song;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.vibeplaylist.TestcontainersConfiguration;
import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.song.SongCatalog.Verdict;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SongCheckerTest {

    @Autowired
    private JdbcClient jdbc;

    private final Queue<Track> lookups = new ConcurrentLinkedQueue<>();

    private SongChecker checker(Map<Track, Verdict> verdicts) {
        return new SongChecker(track -> {
            lookups.add(track);
            return verdicts.get(track);
        }, jdbc);
    }

    /** Tests share one database, so each uses songs nobody else has. */
    private static Track song() {
        return new Track("Song " + UUID.randomUUID(), "Artist");
    }

    @Test
    void dropsOnlySongsKnownToBeMissingAndKeepsTheOrder() {
        Track real = song(), fake = song(), unchecked = song(), alsoReal = song();

        List<Track> kept = checker(Map.of(real, Verdict.FOUND, fake, Verdict.MISSING,
                unchecked, Verdict.UNKNOWN, alsoReal, Verdict.FOUND))
                .dropMissing(List.of(real, fake, unchecked, alsoReal));

        assertThat(kept).containsExactly(real, unchecked, alsoReal);
    }

    @Test
    void aFoundSongIsNeverLookedUpAgain() {
        Track song = song();
        checker(Map.of(song, Verdict.FOUND)).dropMissing(List.of(song));
        lookups.clear();

        assertThat(checker(Map.of()).dropMissing(List.of(new Track(song.title().toUpperCase(), "ARTIST")))).hasSize(1);
        assertThat(lookups).isEmpty();
    }

    @Test
    void anUncheckedSongIsTriedAgainNextTime() {
        Track song = song();
        checker(Map.of(song, Verdict.UNKNOWN)).dropMissing(List.of(song));

        assertThat(checker(Map.of(song, Verdict.MISSING)).dropMissing(List.of(song))).isEmpty();
    }

    @Test
    void aSongTwoRequestsFindAtOnceIsStoredOnce() {
        Track song = song();
        Track sameSong = new Track(song.title().toLowerCase(), "artist");

        assertThat(checker(Map.of(song, Verdict.FOUND, sameSong, Verdict.FOUND)).dropMissing(List.of(song, sameSong)))
                .containsExactly(song, sameSong);
    }

    @Test
    void lookupsRunSideBySide() {
        var together = new java.util.concurrent.CyclicBarrier(3); // a one-at-a-time checker would never get past this
        List<Track> songs = List.of(song(), song(), song());

        List<Track> kept = new SongChecker(track -> {
            try {
                together.await(5, java.util.concurrent.TimeUnit.SECONDS);
                return Verdict.FOUND;
            } catch (Exception e) {
                return Verdict.MISSING;
            }
        }, jdbc).dropMissing(songs);

        assertThat(kept).isEqualTo(songs);
    }
}
