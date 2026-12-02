package dev.vibeplaylist.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import dev.vibeplaylist.playlist.SongLanguage;
import dev.vibeplaylist.playlist.Track;

class VerifyingPlaylistGeneratorTest {

    private static GeneratedPlaylist songs(int count) {
        return new GeneratedPlaylist("Name", "Desc",
                IntStream.rangeClosed(1, count).mapToObj(i -> new Track("Song " + i, "Artist")).toList());
    }

    private static VerifyingPlaylistGenerator dropping(int dropped) {
        return new VerifyingPlaylistGenerator((mood, languages) -> songs(12), tracks -> tracks.subList(dropped, tracks.size()));
    }

    @Test
    void songsTheCheckDropsAreLeftOut() {
        GeneratedPlaylist result = dropping(4).generate("mood", Set.of());

        assertThat(result.name()).isEqualTo("Name");
        assertThat(result.description()).isEqualTo("Desc");
        assertThat(result.tracks()).hasSize(8).doesNotContain(new Track("Song 4", "Artist")).contains(new Track("Song 5", "Artist"));
    }

    @Test
    void tooFewRealSongsIsARetryableFailure() {
        LlmException e = catchThrowableOfType(LlmException.class, () -> dropping(5).generate("mood", Set.of()));

        assertThat(e).isNotNull();
        assertThat(e.isRetryable()).isTrue();
    }

    @Test
    void languagesReachTheWrappedGenerator() {
        Object[] seen = new Object[1];
        new VerifyingPlaylistGenerator((mood, languages) -> {
            seen[0] = languages;
            return songs(12);
        }, tracks -> tracks).generate("mood", Set.of(SongLanguage.ENGLISH));

        assertThat(seen[0]).isEqualTo(Set.of(SongLanguage.ENGLISH));
    }
}
