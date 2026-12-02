package dev.vibeplaylist.song;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.ratelimit.RateLimiter;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Looks songs up in Apple's free iTunes Search API (India store). Apple allows about
 * 20 calls a minute for the whole app, so our own rate limiter guards the calls going out.
 */
public class ITunesCatalog implements SongCatalog {

    private static final Logger log = LoggerFactory.getLogger(ITunesCatalog.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SearchResponse(List<Song> results) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Song(String trackName, String artistName) {}

    private final RestClient restClient;
    private final RateLimiter budget;

    public ITunesCatalog(RestClient restClient, RateLimiter budget) {
        this.restClient = restClient;
        this.budget = budget;
    }

    @Override
    public Verdict lookup(Track track) {
        if (!budget.tryAcquire("itunes").allowed()) {
            return Verdict.UNKNOWN;
        }
        try {
            // Read as text because Apple labels its JSON text/javascript. {term} gets fully escaped by Spring.
            String body = restClient.get()
                    .uri("/search?term={term}&country=IN&media=music&entity=song&limit=10", track.title() + " " + track.artist())
                    .retrieve()
                    .body(String.class);
            SearchResponse response = body == null ? null : JSON.readValue(body, SearchResponse.class);
            if (response == null || response.results() == null) {
                return Verdict.UNKNOWN;
            }
            return response.results().stream()
                    .filter(song -> song.trackName() != null && song.artistName() != null)
                    .anyMatch(song -> SongMatcher.matches(track, song.trackName(), song.artistName()))
                    ? Verdict.FOUND : Verdict.MISSING;
        } catch (RestClientException | JacksonException e) {
            log.warn("iTunes lookup failed: {}", e.getClass().getSimpleName());
            return Verdict.UNKNOWN;
        }
    }
}
