package dev.vibeplaylist.llm;

import java.util.Set;

import dev.vibeplaylist.playlist.SongLanguage;

/**
 * Anything that turns a mood into a playlist. Gemini today; swapping providers
 * (or adding a fallback in Phase 3) means a new implementation, no other changes.
 */
public interface PlaylistGenerator {

    /** @param languages what the songs may be sung in; empty means any language */
    GeneratedPlaylist generate(String mood, Set<SongLanguage> languages);
}
