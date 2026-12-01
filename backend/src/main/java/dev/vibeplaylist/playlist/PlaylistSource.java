package dev.vibeplaylist.playlist;

/** Where a playlist came from: the LLM, or a hand-picked mix used when the LLM failed. */
public enum PlaylistSource {
    LLM,
    FALLBACK
}
