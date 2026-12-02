package dev.vibeplaylist.llm;

import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

import dev.vibeplaylist.playlist.SongLanguage;
import dev.vibeplaylist.playlist.Track;

/**
 * Wraps another generator and removes songs it made up. Sits inside
 * {@link RetryingPlaylistGenerator}, so too many made-up songs means asking again.
 */
public class VerifyingPlaylistGenerator implements PlaylistGenerator {

    private final PlaylistGenerator delegate;
    private final UnaryOperator<List<Track>> dropMissing;

    public VerifyingPlaylistGenerator(PlaylistGenerator delegate, UnaryOperator<List<Track>> dropMissing) {
        this.delegate = delegate;
        this.dropMissing = dropMissing;
    }

    @Override
    public GeneratedPlaylist generate(String mood, Set<SongLanguage> languages) {
        GeneratedPlaylist playlist = delegate.generate(mood, languages);
        List<Track> real = dropMissing.apply(playlist.tracks());
        if (real.size() < PlaylistParser.MIN_TRACKS) {
            throw new LlmException("Only " + real.size() + " songs could be confirmed", true);
        }
        return new GeneratedPlaylist(playlist.name(), playlist.description(), real);
    }
}
