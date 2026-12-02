package dev.vibeplaylist.song;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.client.RestClient;

import dev.vibeplaylist.ratelimit.SlidingWindowRateLimiter;

/** Builds the song checker, with short timeouts: a slow Apple must not hold up a playlist. */
@Configuration
public class SongConfig {

    private static final int CALLS_PER_MINUTE = 20; // Apple's documented limit, "approximately"

    @Bean
    SongChecker songChecker(JdbcClient jdbc, Clock clock) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(4));
        RestClient restClient = RestClient.builder()
                .baseUrl("https://itunes.apple.com")
                .requestFactory(requestFactory)
                .build();
        return new SongChecker(new ITunesCatalog(restClient,
                new SlidingWindowRateLimiter(CALLS_PER_MINUTE, Duration.ofMinutes(1), clock)), jdbc);
    }
}
