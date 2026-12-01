package dev.vibeplaylist.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import dev.vibeplaylist.playlist.Track;

class GeminiPlaylistGeneratorTest {

    private static final String BASE = "https://gemini.test/v1beta";
    private static final String URL = BASE + "/models/test-model:generateContent";

    private MockRestServiceServer server;
    private RestClient.Builder builder;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
    }

    private GeminiPlaylistGenerator generator(String apiKey) {
        return new GeminiPlaylistGenerator(builder.build(), new GeminiProperties(apiKey, "test-model"), new PlaylistParser());
    }

    /** The playlist JSON the model writes, escaped so it can sit inside the "text" field. */
    private static String playlistText() {
        String tracks = IntStream.rangeClosed(1, 10)
                .mapToObj(i -> "{\\\"title\\\":\\\"Song " + i + "\\\",\\\"artist\\\":\\\"Artist " + i + "\\\"}")
                .collect(Collectors.joining(","));
        return "{\\\"name\\\":\\\"Monsoon Chai\\\",\\\"description\\\":\\\"Rain\\\",\\\"tracks\\\":[" + tracks + "]}";
    }

    /** Mirrors the real generateContent response shape. */
    private static String response(String text, String finishReason) {
        return """
                {"candidates":[{"content":{"role":"model","parts":[{"text":"%s"}]},"finishReason":"%s","index":0}],
                 "usageMetadata":{"promptTokenCount":120,"candidatesTokenCount":300,"totalTokenCount":420},
                 "modelVersion":"test-model","responseId":"abc"}
                """.formatted(text, finishReason);
    }

    @Test
    void sendsMoodWithKeyAndJsonModeAndReturnsParsedPlaylist() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "secret-key"))
                .andExpect(jsonPath("$.contents[0].parts[0].text", containsString("rainy Pune evening")))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text", containsString("playlist")))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.generationConfig.responseJsonSchema.required[0]").value("name"))
                .andRespond(withSuccess(response(playlistText(), "STOP"), MediaType.APPLICATION_JSON));

        GeneratedPlaylist result = generator("secret-key").generate("rainy Pune evening");

        assertThat(result.name()).isEqualTo("Monsoon Chai");
        assertThat(result.tracks()).hasSize(10).first().isEqualTo(new Track("Song 1", "Artist 1"));
        server.verify();
    }

    @Test
    void blockedPromptThrows() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"promptFeedback":{"blockReason":"SAFETY","safetyRatings":[]},
                 "usageMetadata":{"promptTokenCount":12,"totalTokenCount":12},"modelVersion":"test-model"}
                """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> generator("k").generate("mood"))
                .isInstanceOf(LlmException.class).hasMessageContaining("SAFETY");
    }

    @Test
    void truncatedAnswerThrows() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess(response("{\\\"name\\\":\\\"Half", "MAX_TOKENS"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> generator("k").generate("mood"))
                .isInstanceOf(LlmException.class).hasMessageContaining("MAX_TOKENS");
    }

    @Test
    void serverErrorBecomesLlmException() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> generator("k").generate("mood")).isInstanceOf(LlmException.class);
    }

    @Test
    void missingApiKeyFailsWithoutCallingGemini() {
        assertThatThrownBy(() -> generator(" ").generate("mood"))
                .isInstanceOf(LlmException.class).hasMessageContaining("GEMINI_API_KEY");
        server.verify(); // no request was expected, so any request would fail this
    }
}
