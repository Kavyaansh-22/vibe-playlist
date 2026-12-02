package dev.vibeplaylist.room;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import dev.vibeplaylist.playlist.SongLanguage;

/** A room as one person sees it. Guest IDs stay out: anyone holding one could act as that guest. */
public record RoomResponse(String code, RoomStatus status, boolean host, Set<SongLanguage> languages,
                           List<MemberView> members, String playlistSlug, int generationsLeft, Instant expiresAt) {

    public record MemberView(String name, String mood, boolean you) {}

    static RoomResponse of(Room room, String viewerGuestId, int maxGenerations) {
        return new RoomResponse(room.code(), room.status(), room.isHost(viewerGuestId), room.languages(),
                room.members().stream()
                        .map(m -> new MemberView(m.name(), m.mood(), m.guestId().equals(viewerGuestId)))
                        .toList(),
                room.playlistSlug(), maxGenerations - room.generations(), room.expiresAt());
    }
}
