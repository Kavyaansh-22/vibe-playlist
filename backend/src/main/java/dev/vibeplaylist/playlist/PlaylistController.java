package dev.vibeplaylist.playlist;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.vibeplaylist.guest.GuestIdFilter;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/playlists")
public class PlaylistController {

    private final PlaylistService service;

    public PlaylistController(PlaylistService service) {
        this.service = service;
    }

    /** 201 Created + Location header pointing at the new playlist, the REST convention for "made a thing". */
    @PostMapping
    public ResponseEntity<PlaylistResponse> create(@Valid @RequestBody CreatePlaylistRequest request,
                                                   @RequestAttribute(GuestIdFilter.ATTRIBUTE) String guestId,
                                                   @RequestHeader(value = "Sec-CH-UA-Mobile", required = false) String mobileHint,
                                                   @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        PlaylistResponse playlist = service.create(request.mood(), request.languages(), guestId, Device.of(mobileHint, userAgent));
        return ResponseEntity.created(URI.create("/api/playlists/" + playlist.slug())).body(playlist);
    }

    @GetMapping("/{slug}")
    public PlaylistResponse get(@PathVariable String slug) {
        return service.get(slug);
    }

    /** For "Copy playlist as text". */
    @GetMapping(value = "/{slug}/text", produces = "text/plain;charset=UTF-8")
    public String text(@PathVariable String slug) {
        PlaylistResponse playlist = service.get(slug);
        StringBuilder text = new StringBuilder(playlist.name()).append("\n\n");
        int number = 1;
        for (Track track : playlist.tracks()) {
            text.append(number++).append(". ").append(track.title()).append(" - ").append(track.artist()).append('\n');
        }
        return text.toString();
    }
}
