package dev.vibeplaylist.llm;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import dev.vibeplaylist.song.SongChecker;

/** Builds the Gemini-backed PlaylistGenerator bean that PlaylistService receives. */
@Configuration
@EnableConfigurationProperties(GeminiProperties.class)
public class GeminiConfig {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

    @Bean
    PlaylistGenerator playlistGenerator(GeminiProperties properties, PlaylistParser parser, SongChecker songs) {
        // Timeouts so a hung Gemini call can't hold a request thread forever.
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(15)); // Gemini usually answers in ~3s

        RestClient restClient = RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory(requestFactory)
                .build();
        GeminiPlaylistGenerator gemini = new GeminiPlaylistGenerator(restClient, properties, parser);
        // 1 try + 2 retries, waiting ~0.5s then ~1s. Worst case ≈ 3 × (15s Gemini + 6s song check) + 1.5s.
        PlaylistGenerator verified = new VerifyingPlaylistGenerator(gemini, songs::dropMissing);
        return new RetryingPlaylistGenerator(verified, 2, Duration.ofMillis(500));
    }
}
