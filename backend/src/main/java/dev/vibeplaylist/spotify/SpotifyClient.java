package dev.vibeplaylist.spotify;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import com.fasterxml.jackson.annotation.JsonProperty;

import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.song.SongMatcher;
import dev.vibeplaylist.spotify.SpotifyException.Reason;

/** Every call to Spotify. Rules checked against developer.spotify.com on 2026-12-02. */
public class SpotifyClient {

    private static final Logger log = LoggerFactory.getLogger(SpotifyClient.class);

    private static final String ACCOUNTS = "https://accounts.spotify.com";
    private static final String API = "https://api.spotify.com/v1";
    private static final Duration DEFAULT_WAIT = Duration.ofSeconds(30); // Spotify counts over 30-second windows

    public record Profile(String accountId, String displayName) {}
    public record CreatedPlaylist(String id, String url) {}

    private record TokenResponse(@JsonProperty("access_token") String accessToken,
                                 @JsonProperty("refresh_token") String refreshToken,
                                 @JsonProperty("expires_in") long expiresIn) {}
    private record ProfileResponse(@JsonProperty("account_id") String accountId,
                                   @JsonProperty("display_name") String displayName) {}
    private record SearchResponse(Tracks tracks) {}
    private record Tracks(List<Item> items) {}
    private record Item(String name, String uri, List<Artist> artists) {}
    private record Artist(String name) {}
    private record PlaylistResponse(String id, @JsonProperty("external_urls") Map<String, String> externalUrls) {}

    private final RestClient restClient;
    private final SpotifyProperties properties;
    private final Clock clock;

    public SpotifyClient(RestClient restClient, SpotifyProperties properties, Clock clock) {
        this.restClient = restClient;
        this.properties = properties;
        this.clock = clock;
    }

    /** Where to send the browser to log in. Spotify sends it back to redirectUri with the same state. */
    public String authorizeUrl(String state) {
        return UriComponentsBuilder.fromUriString(ACCOUNTS + "/authorize")
                .queryParam("client_id", "{id}")
                .queryParam("response_type", "code")
                .queryParam("redirect_uri", "{redirect}")
                .queryParam("scope", "playlist-modify-private") // exports are private; ask for nothing more
                .queryParam("state", "{state}")
                .encode() // before filling in the values, so "&" inside one is escaped
                .buildAndExpand(properties.clientId(), properties.redirectUri(), state)
                .toUriString();
    }

    /** Swaps the one-time code from the login for tokens, proving with our secret that it's us. */
    public SpotifyTokens exchange(String code) {
        return tokens(Map.of("grant_type", "authorization_code", "code", code, "redirect_uri", properties.redirectUri()), null);
    }

    public SpotifyTokens refresh(String refreshToken) {
        return tokens(Map.of("grant_type", "refresh_token", "refresh_token", refreshToken), refreshToken);
    }

    /** @param current kept if Spotify doesn't send a new refresh token */
    private SpotifyTokens tokens(Map<String, String> fields, String current) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.setAll(fields);
        TokenResponse response;
        try {
            response = restClient.post().uri(ACCOUNTS + "/api/token")
                    .headers(h -> h.setBasicAuth(properties.clientId(), properties.clientSecret()))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(TokenResponse.class);
        } catch (RestClientResponseException e) {
            // 400 invalid_grant: the code or refresh token is used up or revoked. A 401 here means OUR secret is wrong.
            if (e.getStatusCode().value() == 400 && e.getResponseBodyAsString().contains("invalid_grant")) {
                throw new SpotifyException(Reason.LOGIN_NEEDED);
            }
            throw failure("token", e);
        } catch (RestClientException e) {
            throw unavailable("token", e);
        }
        if (response == null || response.accessToken() == null || (response.refreshToken() == null && current == null)) {
            throw new SpotifyException(Reason.UNAVAILABLE);
        }
        return new SpotifyTokens(response.accessToken(),
                response.refreshToken() != null ? response.refreshToken() : current,
                clock.instant().plusSeconds(response.expiresIn()));
    }

    public Profile profile(String accessToken) {
        ProfileResponse response = call("profile", () -> restClient.get().uri(API + "/me")
                .headers(h -> h.setBearerAuth(accessToken))
                .retrieve().body(ProfileResponse.class));
        if (response.accountId() == null || response.accountId().isBlank()) {
            log.warn("Spotify profile has no account_id");
            throw new SpotifyException(Reason.UNAVAILABLE);
        }
        return new Profile(response.accountId(), response.displayName());
    }

    /** The first result that really is this song, as a Spotify URI. */
    public Optional<String> findTrack(String accessToken, Track track) {
        SearchResponse response = call("search", () -> restClient.get()
                .uri(API + "/search?q={q}&type=track&limit=10", track.title() + " " + track.artist())
                .headers(h -> h.setBearerAuth(accessToken))
                .retrieve().body(SearchResponse.class));
        if (response.tracks() == null || response.tracks().items() == null) {
            throw new SpotifyException(Reason.UNAVAILABLE);
        }
        return response.tracks().items().stream()
                .filter(item -> item != null && item.name() != null && item.uri() != null && item.artists() != null)
                .filter(item -> item.artists().stream()
                        .anyMatch(artist -> artist.name() != null && SongMatcher.matches(track, item.name(), artist.name())))
                .map(Item::uri)
                .findFirst();
    }

    public CreatedPlaylist createPlaylist(String accessToken, String name, String description) {
        PlaylistResponse response = call("create playlist", () -> restClient.post().uri(API + "/me/playlists")
                .headers(h -> h.setBearerAuth(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", name, "description", description, "public", false))
                .retrieve().body(PlaylistResponse.class));
        if (response.id() == null || response.externalUrls() == null || response.externalUrls().get("spotify") == null) {
            throw new SpotifyException(Reason.UNAVAILABLE);
        }
        return new CreatedPlaylist(response.id(), response.externalUrls().get("spotify"));
    }

    /** At most 100 songs per call; ours have at most 15. */
    public void addTracks(String accessToken, String playlistId, List<String> uris) {
        call("add songs", () -> restClient.post().uri(API + "/playlists/{id}/items", playlistId)
                .headers(h -> h.setBearerAuth(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("uris", uris))
                .retrieve().toBodilessEntity());
    }

    private static <T> T call(String what, Supplier<T> request) {
        T response;
        try {
            response = request.get();
        } catch (RestClientResponseException e) {
            throw switch (e.getStatusCode().value()) {
                case 401 -> new SpotifyException(Reason.LOGIN_NEEDED);
                case 403 -> new SpotifyException(Reason.LIMITED_BETA); // not one of the app's 5 allowed users
                default -> failure(what, e);
            };
        } catch (RestClientException e) {
            throw unavailable(what, e);
        }
        if (response == null) {
            throw new SpotifyException(Reason.UNAVAILABLE);
        }
        return response;
    }

    private static SpotifyException failure(String what, RestClientResponseException e) {
        if (e.getStatusCode().value() == 429) {
            return SpotifyException.rateLimited(retryAfter(e.getResponseHeaders()));
        }
        log.warn("Spotify {} failed: HTTP {}", what, e.getStatusCode().value());
        return new SpotifyException(Reason.UNAVAILABLE);
    }

    private static SpotifyException unavailable(String what, RestClientException e) {
        log.warn("Spotify {} failed: {}", what, e.getClass().getSimpleName()); // never the message: it can hold the URL or body
        return new SpotifyException(Reason.UNAVAILABLE);
    }

    private static Duration retryAfter(HttpHeaders headers) {
        String value = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);
        return value != null && value.matches("\\d{1,6}") ? Duration.ofSeconds(Long.parseLong(value)) : DEFAULT_WAIT;
    }
}
