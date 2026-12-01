package dev.vibeplaylist.common;

import java.time.Instant;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Smallest possible endpoint: proves the web layer is up.
 * For "is the app AND the database healthy?" use /actuator/health instead.
 */
@RestController
@RequestMapping("/api")
public class PingController {

    record Ping(String message, Instant time) {}

    @GetMapping("/ping")
    public Ping ping() {
        return new Ping("vibing", Instant.now());
    }
}
