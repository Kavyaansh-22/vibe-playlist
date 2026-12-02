package dev.vibeplaylist.spotify;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dev.vibeplaylist.account.AccountStore;
import dev.vibeplaylist.guest.GuestIdFilter;
import dev.vibeplaylist.spotify.SpotifyException.Reason;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * "Log in with Spotify" (OAuth authorization code flow) and export. The password is only ever typed at Spotify:
 * we send the browser there, it comes back with a one-time code, and our server swaps that code for tokens.
 */
@RestController
public class SpotifyController {

    private static final Logger log = LoggerFactory.getLogger(SpotifyController.class);
    private static final String STATE = "spotifyState";

    private final SecureRandom random = new SecureRandom();
    private final SpotifyClient spotify;
    private final SpotifyExport export;
    private final SpotifyProperties properties;
    private final AccountStore accounts;

    public SpotifyController(SpotifyClient spotify, SpotifyExport export, SpotifyProperties properties, AccountStore accounts) {
        this.spotify = spotify;
        this.export = export;
        this.properties = properties;
        this.accounts = accounts;
    }

    @GetMapping("/auth/spotify/login")
    public ResponseEntity<Void> login(HttpServletRequest request) {
        if (!properties.enabled()) {
            return done("limited-beta");
        }
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        request.getSession().setAttribute(STATE, state);
        return redirect(spotify.authorizeUrl(state));
    }

    /**
     * Spotify sends the browser back here. The state must be the one this same browser was given: otherwise
     * an attacker could hand someone a callback link and log them into the attacker's account.
     */
    @GetMapping("/auth/spotify/callback")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
                                         @RequestParam(required = false) String state,
                                         @RequestParam(required = false) String error,
                                         @RequestAttribute(GuestIdFilter.ATTRIBUTE) String guestId,
                                         HttpServletRequest request) {
        if (!properties.enabled()) {
            return done("limited-beta");
        }
        if (!isOurs(state, request.getSession(false))) {
            log.warn("Spotify callback with a wrong or used state");
            return done("error");
        }
        if (error != null || code == null) {
            return done("access_denied".equals(error) ? "cancelled" : "error");
        }
        try {
            SpotifyTokens tokens = spotify.exchange(code);
            SpotifyClient.Profile profile = spotify.profile(tokens.accessToken()); // 403 here: not on the allowlist
            long userId = accounts.logIn(profile.accountId(), profile.displayName(), guestId);
            request.changeSessionId(); // an ID someone planted before login must not become a logged-in one
            request.getSession().setAttribute(SpotifyLogin.ATTRIBUTE, new SpotifyLogin(userId, profile.displayName(), tokens));
            return done("connected");
        } catch (SpotifyException e) {
            return done(e.getReason() == Reason.LIMITED_BETA ? "limited-beta" : "error");
        }
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/playlists/{slug}/export/spotify")
    public ResponseEntity<SpotifyExport.Result> export(@PathVariable String slug, HttpServletRequest request) {
        if (!properties.enabled()) {
            throw new SpotifyException(Reason.LIMITED_BETA);
        }
        HttpSession session = request.getSession(false);
        SpotifyLogin login = session == null ? null : (SpotifyLogin) session.getAttribute(SpotifyLogin.ATTRIBUTE);
        if (login == null) {
            throw new SpotifyException(Reason.LOGIN_NEEDED);
        }
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(export.export(slug, login));
        } catch (SpotifyException e) {
            if (e.getReason() == Reason.LOGIN_NEEDED) {
                session.removeAttribute(SpotifyLogin.ATTRIBUTE); // Spotify no longer accepts it
            }
            throw e;
        }
    }

    /** Removed as it is read, so each state works once. */
    private static boolean isOurs(String state, HttpSession session) {
        if (state == null || session == null) {
            return false;
        }
        String expected = (String) session.getAttribute(STATE);
        session.removeAttribute(STATE);
        return expected != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), state.getBytes(StandardCharsets.UTF_8));
    }

    private ResponseEntity<Void> done(String result) {
        return redirect(properties.afterLogin() + "?spotify=" + result);
    }

    private static ResponseEntity<Void> redirect(String url) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(url)).build();
    }
}
