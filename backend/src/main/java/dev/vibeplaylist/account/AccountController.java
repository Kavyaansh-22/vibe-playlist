package dev.vibeplaylist.account;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import dev.vibeplaylist.guest.GuestIdFilter;
import dev.vibeplaylist.spotify.SpotifyLogin;
import dev.vibeplaylist.spotify.SpotifyProperties;

@RestController
public class AccountController {

    public record Me(boolean loggedIn, String displayName, boolean spotifyExport) {}

    private final AccountStore accounts;
    private final SpotifyProperties spotify;

    public AccountController(AccountStore accounts, SpotifyProperties spotify) {
        this.accounts = accounts;
        this.spotify = spotify;
    }

    /** @SessionAttribute reads what login stored in the server-side session; null when not logged in. */
    @GetMapping("/api/me")
    public Me me(@SessionAttribute(name = SpotifyLogin.ATTRIBUTE, required = false) SpotifyLogin login) {
        return new Me(login != null, login == null ? null : login.displayName(), spotify.enabled());
    }

    @GetMapping("/api/me/playlists")
    public List<AccountStore.Summary> playlists(
            @RequestAttribute(GuestIdFilter.ATTRIBUTE) String guestId,
            @SessionAttribute(name = SpotifyLogin.ATTRIBUTE, required = false) SpotifyLogin login) {
        return accounts.playlists(guestId, login == null ? null : login.userId());
    }
}
