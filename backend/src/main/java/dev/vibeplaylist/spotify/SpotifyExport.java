package dev.vibeplaylist.spotify;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import dev.vibeplaylist.playlist.PlaylistResponse;
import dev.vibeplaylist.playlist.PlaylistService;
import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.spotify.SpotifyException.Reason;

/** Copies one of our playlists into the logged-in person's Spotify. */
@Service
public class SpotifyExport {

    public record Result(String url, int added, List<Track> notFound) {}

    private final SpotifyClient spotify;
    private final PlaylistService playlists;
    private final Clock clock;

    public SpotifyExport(SpotifyClient spotify, PlaylistService playlists, Clock clock) {
        this.spotify = spotify;
        this.playlists = playlists;
        this.clock = clock;
    }

    /**
     * Finds every song before creating anything, so a failure there leaves nothing behind.
     * shortcut: if only the last call fails, an empty playlist stays in their Spotify, and exporting twice makes two.
     */
    public Result export(String slug, SpotifyLogin login) {
        PlaylistResponse playlist = playlists.get(slug);
        String token = login.accessToken(spotify, clock);
        List<String> uris = new ArrayList<>();
        List<Track> notFound = new ArrayList<>();
        for (Track track : playlist.tracks()) {
            Optional<String> uri = spotify.findTrack(token, track);
            uri.ifPresentOrElse(uris::add, () -> notFound.add(track));
        }
        if (uris.isEmpty()) {
            throw new SpotifyException(Reason.NO_SONGS);
        }
        SpotifyClient.CreatedPlaylist created = spotify.createPlaylist(token, playlist.name(), playlist.description());
        spotify.addTracks(token, created.id(), uris);
        return new Result(created.url(), uris.size(), notFound);
    }
}
