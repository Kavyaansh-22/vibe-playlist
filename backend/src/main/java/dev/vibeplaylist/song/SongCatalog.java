package dev.vibeplaylist.song;

import dev.vibeplaylist.playlist.Track;

/** A music catalogue we can ask "does this song exist?". iTunes today, maybe Spotify later. */
public interface SongCatalog {

    enum Verdict { FOUND, MISSING, UNKNOWN }

    /** UNKNOWN means we couldn't check (no budget left, or the catalogue is down), not that the song is fake. */
    Verdict lookup(Track track);
}
