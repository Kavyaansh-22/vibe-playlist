package dev.vibeplaylist.llm;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Builds the Gemini-backed PlaylistGenerator bean that PlaylistService receives. */
@Configuration
@EnableConfigurationProperties(GeminiProperties.class)
public class GeminiConfig {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

    @Bean
    PlaylistGenerator playlistGenerator(GeminiProperties properties, PlaylistParser parser) {
        // Timeouts so a hung Gemini call can't hold a request thread forever.
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(30));

        RestClient restClient = RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory(requestFactory)
                .build();
        return new GeminiPlaylistGenerator(restClient, properties, parser);
    }
}
