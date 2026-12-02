package dev.vibeplaylist.llm;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;

import dev.vibeplaylist.playlist.Track;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Turns the LLM's raw JSON text into a playlist we trust.
 * Never trust LLM output: it can be malformed, incomplete, repetitive or too long.
 */
@Component
public class PlaylistParser {

    public static final int MIN_TRACKS = 8;
    static final int MAX_TRACKS = 15;
    private static final int MAX_NAME = 60;
    private static final int MAX_DESCRIPTION = 200;

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    // Shapes of the raw JSON; any field may be missing (null).
    private record RawPlaylist(String name, String description, List<RawTrack> tracks) {}
    private record RawTrack(String title, String artist) {}

    public GeneratedPlaylist parse(String json) {
        RawPlaylist raw;
        try {
            raw = JSON.readValue(json, RawPlaylist.class);
        } catch (JacksonException e) {
            throw new LlmException("LLM response is not valid playlist JSON", true, e);
        }
        if (raw == null || isBlank(raw.name())) {
            throw new LlmException("LLM response has no playlist name", true);
        }
        if (raw.tracks() == null) {
            throw new LlmException("LLM response has no tracks", true);
        }

        List<Track> tracks = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (RawTrack t : raw.tracks()) {
            if (tracks.size() == MAX_TRACKS) break;
            if (t == null || isBlank(t.title()) || isBlank(t.artist())) continue;
            Track track = new Track(t.title().strip(), t.artist().strip());
            // Same song in different letter case counts as a duplicate.
            if (seen.add((track.title() + "|" + track.artist()).toLowerCase(Locale.ROOT))) {
                tracks.add(track);
            }
        }
        if (tracks.size() < MIN_TRACKS) {
            throw new LlmException("LLM returned only " + tracks.size() + " usable tracks", true);
        }

        String description = raw.description() == null ? "" : raw.description();
        return new GeneratedPlaylist(cut(raw.name(), MAX_NAME), cut(description, MAX_DESCRIPTION), List.copyOf(tracks));
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String cut(String s, int max) {
        String stripped = s.strip();
        return stripped.length() <= max ? stripped : stripped.substring(0, max);
    }
}
