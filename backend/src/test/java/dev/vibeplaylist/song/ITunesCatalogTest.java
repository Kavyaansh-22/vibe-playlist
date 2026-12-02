package dev.vibeplaylist.song;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.DefaultResponseCreator;
import org.springframework.web.client.RestClient;

import dev.vibeplaylist.playlist.Track;
import dev.vibeplaylist.ratelimit.SlidingWindowRateLimiter;
import dev.vibeplaylist.song.SongCatalog.Verdict;

class ITunesCatalogTest {

    private static final Track SONG = new Track("Tum Se Hi", "Mohit Chauhan");

    private RestClient.Builder builder;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder().baseUrl("https://itunes.test");
        server = MockRestServiceServer.bindTo(builder).build();
    }

    private ITunesCatalog catalog(int callsPerMinute) {
        return new ITunesCatalog(builder.build(),
                new SlidingWindowRateLimiter(callsPerMinute, Duration.ofMinutes(1), Clock.systemUTC()));
    }

    /** Apple labels its JSON text/javascript, so the fake does too. */
    private static DefaultResponseCreator apple(String json) {
        return withSuccess(json, MediaType.parseMediaType("text/javascript; charset=utf-8"));
    }

    @Test
    void songInTheResultsIsFound() {
        server.expect(once(), queryParam("term", "Tum%20Se%20Hi%20Mohit%20Chauhan"))
                .andExpect(requestTo(org.hamcrest.Matchers.startsWith("https://itunes.test/search?")))
                .andExpect(queryParam("country", "IN"))
                .andExpect(queryParam("entity", "song"))
                .andRespond(apple("""
                        {"resultCount":2,"results":[
                          {"wrapperType":"track","trackName":"Other Song","artistName":"Someone"},
                          {"wrapperType":"track","trackName":"Tum Se Hi (From \\"Jab We Met\\")","artistName":"Pritam & Mohit Chauhan"}]}
                        """));

        assertThat(catalog(20).lookup(SONG)).isEqualTo(Verdict.FOUND);
        server.verify();
    }

    @Test
    void specialCharactersAreEscapedSoTheyCannotAddParameters() {
        server.expect(queryParam("term", "a%26country%3DUS%20R%26B%20%2B"))
                .andExpect(queryParam("country", "IN"))
                .andRespond(apple("{\"resultCount\":0,\"results\":[]}"));

        catalog(20).lookup(new Track("a&country=US", "R&B +"));
        server.verify();
    }

    @Test
    void noResultsMeansMissing() {
        server.expect(anything()).andRespond(apple("{\"resultCount\":0,\"results\":[]}"));

        assertThat(catalog(20).lookup(SONG)).isEqualTo(Verdict.MISSING);
    }

    @Test
    void onlyOtherSongsMeansMissing() {
        server.expect(anything()).andRespond(apple(
                "{\"resultCount\":1,\"results\":[{\"trackName\":\"Tum Se Hi\",\"artistName\":\"Karaoke Crew\"}]}"));

        assertThat(catalog(20).lookup(SONG)).isEqualTo(Verdict.MISSING);
    }

    @Test
    void appleRefusingIsUnknownNotMissing() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThat(catalog(20).lookup(SONG)).isEqualTo(Verdict.UNKNOWN);
    }

    @Test
    void timeoutIsUnknown() {
        server.expect(anything()).andRespond(withException(new IOException("timed out")));

        assertThat(catalog(20).lookup(SONG)).isEqualTo(Verdict.UNKNOWN);
    }

    @Test
    void unreadableAnswerIsUnknown() {
        server.expect(anything()).andRespond(apple("<html>busy</html>"));

        assertThat(catalog(20).lookup(SONG)).isEqualTo(Verdict.UNKNOWN);
    }

    @Test
    void answerWithoutResultsIsUnknown() {
        server.expect(anything()).andRespond(apple("{\"errorMessage\":\"busy\"}"));

        assertThat(catalog(20).lookup(SONG)).isEqualTo(Verdict.UNKNOWN);
    }

    @Test
    void usedUpBudgetIsUnknownWithoutCallingApple() {
        server.expect(once(), anything()).andRespond(apple("{\"resultCount\":0,\"results\":[]}"));
        ITunesCatalog catalog = catalog(1);

        assertThat(catalog.lookup(SONG)).isEqualTo(Verdict.MISSING);
        assertThat(catalog.lookup(SONG)).isEqualTo(Verdict.UNKNOWN);
        server.verify();
    }
}
