package dev.vibeplaylist.llm;

/**
 * Anything that turns a mood into a playlist. Gemini today; swapping providers
 * (or adding a fallback in Phase 3) means a new implementation, no other changes.
 */
public interface PlaylistGenerator {

    GeneratedPlaylist generate(String mood);
}
