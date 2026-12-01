package dev.vibeplaylist.quota;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import dev.vibeplaylist.common.LimitProperties;

/**
 * Daily per-guest quota for AI playlists ("5 per day, resets at midnight IST").
 *
 * <p>Usage is reserve-then-release: take a slot before calling the LLM, and give it back
 * if the LLM didn't actually produce the playlist (e.g. we served a fallback).
 *
 * <p>The counter lives in Postgres, not memory, so it survives restarts and works with
 * several app instances.
 */
@Service
public class QuotaService {

    private final JdbcClient jdbc;
    private final Clock clock;
    private final int dailyLimit;
    private final ZoneId zone;

    public QuotaService(JdbcClient jdbc, Clock clock, LimitProperties limits) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.dailyLimit = limits.dailyPlaylists();
        this.zone = limits.zone();
    }

    public QuotaStatus status(String guestId) {
        LocalDate today = today();
        int used = jdbc.sql("SELECT used FROM daily_quota WHERE guest_id = :guest AND day = :day")
                .param("guest", guestId)
                .param("day", today)
                .query(Integer.class)
                .optional()
                .orElse(0);
        return new QuotaStatus(dailyLimit, used, Math.max(0, dailyLimit - used), resetsAt(today));
    }

    /**
     * Takes one slot, or throws if today's quota is used up.
     *
     * <p>One atomic statement, so two requests at the same instant can't both squeeze in:
     * <ul>
     *   <li>No row yet for (guest, today): INSERT it with used = 1.</li>
     *   <li>Row exists: Postgres locks it and runs the UPDATE, but only WHERE used < limit.</li>
     *   <li>RETURNING gives back the new count; no row returned means the WHERE failed, i.e. full.</li>
     * </ul>
     * A "SELECT used, check in Java, then UPDATE" version would let concurrent requests read
     * the same old value and both pass.
     */
    public Reservation reserve(String guestId) {
        LocalDate today = today();
        boolean reserved = jdbc.sql("""
                        INSERT INTO daily_quota (guest_id, day, used) VALUES (:guest, :day, 1)
                        ON CONFLICT (guest_id, day) DO UPDATE SET used = daily_quota.used + 1
                        WHERE daily_quota.used < :limit
                        RETURNING used
                        """)
                .param("guest", guestId)
                .param("day", today)
                .param("limit", dailyLimit)
                .query(Integer.class)
                .optional()
                .isPresent();
        if (!reserved) {
            throw new QuotaExceededException(resetsAt(today));
        }
        return new Reservation(guestId, today);
    }

    /** Gives a slot back to the day it was taken from (which may be yesterday if we crossed midnight). */
    public void release(Reservation reservation) {
        jdbc.sql("UPDATE daily_quota SET used = used - 1 WHERE guest_id = :guest AND day = :day AND used > 0")
                .param("guest", reservation.guestId())
                .param("day", reservation.day())
                .update();
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    private Instant resetsAt(LocalDate day) {
        return day.plusDays(1).atStartOfDay(zone).toInstant();
    }
}
