package dev.vibeplaylist.playlist;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
    public ResponseEntity<PlaylistResponse> create(@Valid @RequestBody CreatePlaylistRequest request) {
        PlaylistResponse playlist = service.create(request.mood());
        return ResponseEntity.created(URI.create("/api/playlists/" + playlist.slug())).body(playlist);
    }

    @GetMapping("/{slug}")
    public PlaylistResponse get(@PathVariable String slug) {
        return service.get(slug);
    }
}
