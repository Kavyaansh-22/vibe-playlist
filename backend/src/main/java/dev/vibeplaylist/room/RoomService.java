package dev.vibeplaylist.room;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import dev.vibeplaylist.playlist.PlaylistResponse;
import dev.vibeplaylist.playlist.Device;
import dev.vibeplaylist.playlist.PlaylistService;
import dev.vibeplaylist.playlist.PlaylistSource;
import dev.vibeplaylist.playlist.SongLanguage;

@Service
public class RoomService {

    /** No I, O, 0 or 1: codes get read out loud and typed on phones. 32^6 ≈ 1 billion codes. */
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;

    private final SecureRandom random = new SecureRandom();
    private final RoomStore rooms;
    private final PlaylistService playlists;
    private final RoomProperties properties;

    public RoomService(RoomStore rooms, PlaylistService playlists, RoomProperties properties) {
        this.rooms = rooms;
        this.playlists = playlists;
        this.properties = properties;
    }

    public RoomResponse create(Set<SongLanguage> languages, String guestId) {
        String code;
        do {
            code = newCode();
        } while (!rooms.insert(code, guestId, languages));
        return view(code, guestId);
    }

    public RoomResponse view(String code, String guestId) {
        return RoomResponse.of(load(code), guestId, properties.maxGenerations());
    }

    public RoomResponse submit(String code, String guestId, String name, String mood) {
        rooms.submit(clean(code), guestId, name, mood);
        return view(code, guestId);
    }

    /**
     * Lock, generate, finish. Not one transaction: Gemini takes seconds, and the row lock must
     * not be held that long. The GENERATING status does the locking in between.
     */
    public RoomResponse generate(String code, String guestId, Device device) {
        Room room = load(code);
        if (!room.isHost(guestId)) {
            throw RoomException.notHost();
        }
        OffsetDateTime attempt = rooms.startGenerating(room.id()).orElseThrow(() -> whyNot(load(code)));

        PlaylistResponse playlist;
        try {
            List<Room.Member> members = load(code).members(); // read after locking: these can't change now
            playlist = playlists.createForGroup(blend(members), label(members), room.languages(), guestId, device);
        } catch (RuntimeException e) { // no quota left, or something broke: let the host try again
            rooms.cancel(room.id(), attempt);
            throw e;
        }
        boolean fromLlm = playlist.source() == PlaylistSource.LLM;
        if (!fromLlm && room.playlistSlug() != null) {
            rooms.cancel(room.id(), attempt); // a backup mix must not replace the blend they already have
        } else {
            rooms.finish(room.id(), attempt, playlist.slug(), fromLlm);
        }
        return view(code, guestId);
    }

    private RoomException whyNot(Room room) {
        if (room.status() == RoomStatus.GENERATING) {
            return RoomException.conflict("Your playlist is already being made");
        }
        if (room.generations() >= properties.maxGenerations()) {
            return RoomException.conflict("This room has used all its playlists");
        }
        return RoomException.conflict("A blend needs at least two moods");
    }

    /** One numbered line per person. Names are left out: Gemini doesn't need them. */
    private static String blend(List<Room.Member> members) {
        StringBuilder lines = new StringBuilder();
        for (int i = 0; i < members.size(); i++) {
            lines.append(i + 1).append(". ").append(members.get(i).mood()).append('\n');
        }
        return lines.toString().strip();
    }

    /** At most 12 + 8 × 20 + 7 × 2 = 186 characters, within the playlist's 200. */
    private static String label(List<Room.Member> members) {
        return "Group vibe: " + members.stream().map(Room.Member::name).collect(Collectors.joining(", "));
    }

    private Room load(String code) {
        return rooms.find(clean(code)).orElseThrow(RoomException::notFound);
    }

    private static String clean(String code) {
        return code.toUpperCase(Locale.ROOT);
    }

    private String newCode() {
        return random.ints(CODE_LENGTH, 0, CODE_ALPHABET.length())
                .mapToObj(i -> String.valueOf(CODE_ALPHABET.charAt(i)))
                .collect(Collectors.joining());
    }
}
