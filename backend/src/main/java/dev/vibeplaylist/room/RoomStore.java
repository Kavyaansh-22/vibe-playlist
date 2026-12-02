package dev.vibeplaylist.room;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import dev.vibeplaylist.playlist.SongLanguage;

/**
 * The room tables. Two things must never interleave: someone adding a mood and the host
 * locking the room. Both take the lock on the room's row, so one always waits for the other.
 * No method here calls anything slow, so the lock is only held for milliseconds.
 */
@Repository
public class RoomStore {

    /** Longer than any real generation, so a room still GENERATING after this was abandoned by a crash. */
    private static final Duration ABANDONED_AFTER = Duration.ofMinutes(2);

    private final JdbcClient jdbc;
    private final Clock clock;
    private final RoomProperties properties;

    public RoomStore(JdbcClient jdbc, Clock clock, RoomProperties properties) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.properties = properties;
    }

    /** False if the code is already taken. */
    boolean insert(String code, String hostGuestId, Set<SongLanguage> languages) {
        OffsetDateTime now = now();
        return jdbc.sql("""
                        INSERT INTO room (code, host_guest_id, languages, created_at, expires_at)
                        VALUES (:code, :host, :languages, :now, :expires)
                        ON CONFLICT (code) DO NOTHING
                        """)
                .param("code", code)
                .param("host", hostGuestId)
                .param("languages", languages.stream().sorted().map(Enum::name).collect(Collectors.joining(",")))
                .param("now", now)
                .param("expires", now.plus(properties.ttl()))
                .update() == 1;
    }

    /** One transaction, so the room and its members come from the same moment. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<Room> find(String code) {
        return jdbc.sql("SELECT * FROM room WHERE code = :code AND expires_at > :now")
                .param("code", code)
                .param("now", now())
                .query((rs, n) -> toRoom(rs))
                .optional();
    }

    /**
     * Adds or replaces one guest's mood. FOR UPDATE locks the room's row until this transaction
     * ends, so joins happen one at a time and the member count can't go stale.
     */
    @Transactional
    public void submit(String code, String guestId, String name, String mood) {
        RoomRow room = jdbc.sql("SELECT id, status FROM room WHERE code = :code AND expires_at > :now FOR UPDATE")
                .param("code", code)
                .param("now", now())
                .query((rs, n) -> new RoomRow(rs.getLong("id"), RoomStatus.valueOf(rs.getString("status"))))
                .optional()
                .orElseThrow(RoomException::notFound);
        if (room.status() != RoomStatus.OPEN) {
            throw RoomException.conflict("This room is locked, so moods can't change any more");
        }
        int others = jdbc.sql("SELECT count(*) FROM room_member WHERE room_id = :room AND guest_id <> :guest")
                .param("room", room.id())
                .param("guest", guestId)
                .query(Integer.class)
                .single();
        if (others >= properties.maxMembers()) {
            throw RoomException.conflict("This room is full");
        }
        jdbc.sql("""
                        INSERT INTO room_member (room_id, guest_id, name, mood, joined_at)
                        VALUES (:room, :guest, :name, :mood, :now)
                        ON CONFLICT (room_id, guest_id) DO UPDATE SET name = excluded.name, mood = excluded.mood
                        """)
                .param("room", room.id())
                .param("guest", guestId)
                .param("name", name)
                .param("mood", mood)
                .param("now", now())
                .update();
    }

    private record RoomRow(long id, RoomStatus status) {}

    /**
     * Locks the room for generating and returns when that started, which identifies this attempt.
     * A single UPDATE, so of two simultaneous clicks exactly one finds the room not GENERATING.
     */
    Optional<OffsetDateTime> startGenerating(long roomId) {
        OffsetDateTime now = now();
        int updated = jdbc.sql("""
                        UPDATE room SET status = 'GENERATING', generating_since = :now
                        WHERE id = :id AND expires_at > :now AND generations < :max
                          AND (status <> 'GENERATING' OR generating_since < :abandoned)
                          AND (SELECT count(*) FROM room_member WHERE room_id = :id) >= 2
                        """)
                .param("id", roomId)
                .param("now", now)
                .param("max", properties.maxGenerations())
                .param("abandoned", now.minus(ABANDONED_AFTER))
                .update();
        return updated == 1 ? Optional.of(now) : Optional.empty();
    }

    /** Does nothing if a newer attempt has taken over since, so a late result can't replace its playlist. */
    void finish(long roomId, OffsetDateTime attempt, String playlistSlug, boolean countsAsGeneration) {
        jdbc.sql("""
                        UPDATE room SET status = 'DONE', generating_since = NULL, playlist_slug = :slug,
                                        generations = generations + :used
                        WHERE id = :id AND generating_since = :attempt
                        """)
                .param("id", roomId)
                .param("attempt", attempt)
                .param("slug", playlistSlug)
                .param("used", countsAsGeneration ? 1 : 0)
                .update();
    }

    /** Back to how the room was: DONE if it already had a playlist, otherwise open for moods again. */
    void cancel(long roomId, OffsetDateTime attempt) {
        jdbc.sql("""
                        UPDATE room SET generating_since = NULL,
                                        status = CASE WHEN playlist_slug IS NULL THEN 'OPEN' ELSE 'DONE' END
                        WHERE id = :id AND generating_since = :attempt
                        """)
                .param("id", roomId)
                .param("attempt", attempt)
                .update();
    }

    /** Members go with their room (ON DELETE CASCADE). */
    int deleteExpired() {
        return jdbc.sql("DELETE FROM room WHERE expires_at <= :now").param("now", now()).update();
    }

    private Room toRoom(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        String languages = rs.getString("languages");
        return new Room(id, rs.getString("code"), rs.getString("host_guest_id"),
                Arrays.stream(languages.split(",")).filter(l -> !l.isEmpty()).map(SongLanguage::valueOf)
                        .collect(Collectors.toUnmodifiableSet()),
                RoomStatus.valueOf(rs.getString("status")), rs.getInt("generations"),
                rs.getString("playlist_slug"), rs.getObject("expires_at", OffsetDateTime.class).toInstant(), members(id));
    }

    private List<Room.Member> members(long roomId) {
        return jdbc.sql("SELECT guest_id, name, mood FROM room_member WHERE room_id = :room ORDER BY joined_at, guest_id")
                .param("room", roomId)
                .query(Room.Member.class)
                .list();
    }

    /** Postgres stores microseconds; trimming keeps "attempt" equal to what the database holds. */
    private OffsetDateTime now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS).atOffset(ZoneOffset.UTC);
    }
}
