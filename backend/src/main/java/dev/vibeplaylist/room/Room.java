package dev.vibeplaylist.room;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import dev.vibeplaylist.playlist.SongLanguage;

/** A room as stored, including guest IDs, so it never leaves the server; see RoomResponse. */
record Room(long id, String code, String hostGuestId, Set<SongLanguage> languages, RoomStatus status,
            int generations, String playlistSlug, Instant expiresAt, List<Member> members) {

    record Member(String guestId, String name, String mood) {}

    boolean isHost(String guestId) {
        return hostGuestId.equals(guestId);
    }
}
