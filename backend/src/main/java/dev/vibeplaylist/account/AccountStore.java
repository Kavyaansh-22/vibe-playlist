package dev.vibeplaylist.account;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** People, the browsers that are theirs, and the playlists made in those browsers. */
@Repository
public class AccountStore {

    public record Summary(String slug, String name, String mood, String source, Instant createdAt) {}

    private final JdbcClient jdbc;
    private final Clock clock;

    public AccountStore(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Creates the person on their first login, and marks this browser as theirs. Returns their ID. */
    @Transactional
    public long logIn(String spotifyAccountId, String displayName, String guestId) {
        OffsetDateTime now = clock.instant().atOffset(ZoneOffset.UTC);
        long userId = jdbc.sql("""
                        INSERT INTO app_user (spotify_account_id, display_name, created_at, last_login_at)
                        VALUES (:account, :name, :now, :now)
                        ON CONFLICT (spotify_account_id) DO UPDATE
                        SET display_name = excluded.display_name, last_login_at = excluded.last_login_at
                        RETURNING id
                        """)
                .param("account", spotifyAccountId)
                .param("name", displayName)
                .param("now", now)
                .query(Long.class)
                .single();
        jdbc.sql("""
                        INSERT INTO guest_account (guest_id, user_id) VALUES (:guest, :user)
                        ON CONFLICT (guest_id) DO UPDATE SET user_id = excluded.user_id
                        """)
                .param("guest", guestId)
                .param("user", userId)
                .update();
        return userId;
    }

    /**
     * This browser's playlists, plus those from the person's other browsers if they are logged in.
     * shortcut: the newest 50; add paging if anyone makes more.
     */
    public List<Summary> playlists(String guestId, Long userId) {
        return jdbc.sql("""
                        SELECT slug, name, mood, source, created_at FROM playlist
                        WHERE guest_id = :guest
                           OR guest_id IN (SELECT guest_id FROM guest_account WHERE user_id = :user)
                        ORDER BY created_at DESC, id DESC
                        LIMIT 50
                        """)
                .param("guest", guestId)
                .param("user", userId, java.sql.Types.BIGINT) // typed, because it is null when nobody is logged in
                .query((rs, n) -> new Summary(rs.getString("slug"), rs.getString("name"), rs.getString("mood"),
                        rs.getString("source"), rs.getObject("created_at", OffsetDateTime.class).toInstant()))
                .list();
    }
}
