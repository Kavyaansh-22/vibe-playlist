package dev.vibeplaylist.song;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.song.SongCatalog.Verdict;

/** Drops songs the catalogue says don't exist. When it can't tell, the song stays. */
public class SongChecker {

    private static final Logger log = LoggerFactory.getLogger(SongChecker.class);

    private final SongCatalog catalog;
    private final JdbcClient jdbc;

    public SongChecker(SongCatalog catalog, JdbcClient jdbc) {
        this.catalog = catalog;
        this.jdbc = jdbc;
    }

    public List<Track> dropMissing(List<Track> tracks) {
        Set<String> known = known(tracks);
        Map<Track, Future<Verdict>> lookups = new HashMap<>();
        // Each lookup waits on the network, so run them side by side. Virtual threads make
        // that cheap; closing the executor waits for all of them to finish.
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Track track : tracks) {
                if (!known.contains(SongMatcher.key(track))) {
                    lookups.put(track, executor.submit(() -> catalog.lookup(track)));
                }
            }
        }

        Map<Verdict, Integer> counts = new HashMap<>();
        lookups.forEach((track, lookup) -> {
            counts.merge(lookup.resultNow(), 1, Integer::sum);
            if (lookup.resultNow() == Verdict.FOUND) {
                remember(track);
            }
        });
        log.info("Song check: {} known, {} found, {} missing, {} unchecked", tracks.size() - lookups.size(),
                counts.getOrDefault(Verdict.FOUND, 0), counts.getOrDefault(Verdict.MISSING, 0),
                counts.getOrDefault(Verdict.UNKNOWN, 0));
        return tracks.stream()
                .filter(track -> !lookups.containsKey(track) || lookups.get(track).resultNow() != Verdict.MISSING)
                .toList();
    }

    private Set<String> known(List<Track> tracks) {
        if (tracks.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jdbc.sql("SELECT song_key FROM known_song WHERE song_key IN (:keys)")
                .param("keys", tracks.stream().map(SongMatcher::key).toList())
                .query(String.class)
                .list());
    }

    private void remember(Track track) {
        jdbc.sql("INSERT INTO known_song (song_key) VALUES (:key) ON CONFLICT DO NOTHING")
                .param("key", SongMatcher.key(track))
                .update();
    }
}
