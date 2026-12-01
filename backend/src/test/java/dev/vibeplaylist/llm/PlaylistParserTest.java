package dev.vibeplaylist.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import dev.vibeplaylist.playlist.Track;

class PlaylistParserTest {

    private final PlaylistParser parser = new PlaylistParser();

    /** Builds {"title":"Song 1","artist":"Artist 1"}, ... for n tracks. */
    private static String tracks(int n) {
        return IntStream.rangeClosed(1, n)
                .mapToObj(i -> "{\"title\":\"Song " + i + "\",\"artist\":\"Artist " + i + "\"}")
                .collect(Collectors.joining(","));
    }

    private static String playlistJson(String name, String trackJson) {
        return "{\"name\":" + name + ",\"description\":\"Chai and rain\",\"tracks\":[" + trackJson + "]}";
    }

    @Test
    void parsesValidResponse() {
        String json = playlistJson("\"Monsoon Chai\"",
                "{\"title\":\"Tum Se Hi\",\"artist\":\"Mohit Chauhan\"}," + tracks(9));

        GeneratedPlaylist result = parser.parse(json);

        assertThat(result.name()).isEqualTo("Monsoon Chai");
        assertThat(result.description()).isEqualTo("Chai and rain");
        assertThat(result.tracks()).hasSize(10);
        assertThat(result.tracks().getFirst()).isEqualTo(new Track("Tum Se Hi", "Mohit Chauhan"));
    }

    @Test
    void ignoresUnknownFields() {
        String json = "{\"name\":\"X\",\"description\":\"d\",\"mood_score\":9,\"tracks\":[" + tracks(10) + "]}";

        assertThat(parser.parse(json).tracks()).hasSize(10);
    }

    @Test
    void rejectsMalformedJson() {
        assertThatThrownBy(() -> parser.parse("{\"name\": \"oops\", \"tracks\": [")).isInstanceOf(LlmException.class);
    }

    @Test
    void rejectsNonJsonText() {
        assertThatThrownBy(() -> parser.parse("Sure! Here is your playlist: ...")).isInstanceOf(LlmException.class);
    }

    @Test
    void rejectsBlankName() {
        assertThatThrownBy(() -> parser.parse(playlistJson("\"  \"", tracks(10)))).isInstanceOf(LlmException.class);
    }

    @Test
    void rejectsMissingTracks() {
        assertThatThrownBy(() -> parser.parse("{\"name\":\"X\",\"description\":\"d\"}")).isInstanceOf(LlmException.class);
    }

    @Test
    void rejectsTooFewTracks() {
        assertThatThrownBy(() -> parser.parse(playlistJson("\"X\"", tracks(7)))).isInstanceOf(LlmException.class);
    }

    @Test
    void acceptsExactlyMinimumTracks() {
        assertThat(parser.parse(playlistJson("\"X\"", tracks(8))).tracks()).hasSize(8);
    }

    @Test
    void keepsOnlyFirstFifteenTracks() {
        List<Track> result = parser.parse(playlistJson("\"X\"", tracks(20))).tracks();

        assertThat(result).hasSize(15);
        assertThat(result.getLast()).isEqualTo(new Track("Song 15", "Artist 15"));
    }

    @Test
    void dropsBlankAndDuplicateTracksAndTrimsText() {
        String json = playlistJson("\"  Late Night  \"",
                "{\"title\":\" Kun Faya Kun \",\"artist\":\"A.R. Rahman\"},"
                        + "{\"title\":\"kun faya kun\",\"artist\":\"a.r. rahman\"},"   // duplicate, different case
                        + "{\"title\":\"\",\"artist\":\"Nobody\"},"                    // blank title
                        + "{\"title\":\"No Artist\"},"                                 // missing artist
                        + tracks(8));

        GeneratedPlaylist result = parser.parse(json);

        assertThat(result.name()).isEqualTo("Late Night");
        assertThat(result.tracks()).hasSize(9);
        assertThat(result.tracks().getFirst()).isEqualTo(new Track("Kun Faya Kun", "A.R. Rahman"));
    }

    @Test
    void cutsOverlongNameAndDescription() {
        String longText = "a".repeat(500);
        String json = "{\"name\":\"" + longText + "\",\"description\":\"" + longText + "\",\"tracks\":[" + tracks(10) + "]}";

        GeneratedPlaylist result = parser.parse(json);

        assertThat(result.name()).hasSize(60);
        assertThat(result.description()).hasSize(200);
    }
}
