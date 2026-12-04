package dev.vibeplaylist.playlist;

import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Site-wide numbers for the home page. Public for a minute, so the CDN answers most visits and the
 * database counts at most about once a minute per edge location.
 */
@RestController
public class StatsController {

    public record Stats(long playlists) {}

    private final PlaylistRepository playlists;

    public StatsController(PlaylistRepository playlists) {
        this.playlists = playlists;
    }

    @GetMapping("/api/stats")
    public ResponseEntity<Stats> stats() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(1)).cachePublic())
                .body(new Stats(playlists.count()));
    }
}
