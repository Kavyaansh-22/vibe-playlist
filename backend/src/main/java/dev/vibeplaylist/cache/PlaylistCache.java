package dev.vibeplaylist.cache;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import dev.vibeplaylist.llm.GeneratedPlaylist;
import dev.vibeplaylist.playlist.SongLanguage;
import tools.jackson.databind.json.JsonMapper;

/**
 * Remembers Gemini's result for each mood, in Postgres so it survives restarts.
 *
 * <p>shortcut: two people sending a brand-new mood at the same instant both miss and both call
 * Gemini (the later result wins). Add a per-key lock if that ever costs real money.
 * <p>shortcut: expired rows stay until their mood is asked for again; add a cleanup job if the table gets big.
 */
@Service
public class PlaylistCache {

    private static final Logger log = LoggerFactory.getLogger(PlaylistCache.class);

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Clock clock;
    private final Duration ttl;

    public PlaylistCache(JdbcClient jdbc, JsonMapper json, Clock clock, @Value("${cache.ttl}") Duration ttl) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
        this.ttl = ttl;
    }

    public Optional<GeneratedPlaylist> find(String mood, Set<SongLanguage> languages) {
        MoodKey key = MoodKey.of(mood, languages);
        Optional<GeneratedPlaylist> found = jdbc.sql("""
                        SELECT playlist::text FROM playlist_cache
                        WHERE mood_hash = :hash AND created_at > :oldestValid
                        """)
                .param("hash", key.hash())
                .param("oldestValid", now().minus(ttl))
                .query(String.class)
                .optional()
                .map(text -> json.readValue(text, GeneratedPlaylist.class));
        // The hash, not the mood: moods are personal, so they stay out of the logs.
        log.info("Playlist cache {} key={}", found.isPresent() ? "HIT" : "MISS", key.hash().substring(0, 12));
        return found;
    }

    public void put(String mood, Set<SongLanguage> languages, GeneratedPlaylist playlist) {
        MoodKey key = MoodKey.of(mood, languages);
        jdbc.sql("""
                        INSERT INTO playlist_cache (mood_hash, mood, playlist, created_at)
                        VALUES (:hash, :mood, CAST(:playlist AS jsonb), :now)
                        ON CONFLICT (mood_hash) DO UPDATE
                        SET playlist = excluded.playlist, created_at = excluded.created_at
                        """)
                .param("hash", key.hash())
                .param("mood", key.normalized())
                .param("playlist", json.writeValueAsString(playlist))
                .param("now", now())
                .update();
    }

    private OffsetDateTime now() {
        return clock.instant().atOffset(ZoneOffset.UTC);
    }
}
