package dev.vibeplaylist.playlist;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.vibeplaylist.llm.GeneratedPlaylist;

class FallbackPlaylistsTest {

    private final FallbackPlaylists fallbacks = new FallbackPlaylists();

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({
            "'rainy Pune evening, chai',        Cozy & Calm",
            "'feeling low and nostalgic',       Cozy & Calm",
            "'Goa road trip with friends',      Turn It Up",
            "'GYM HYPE',                        Turn It Up",
            "'exam ke pehle wali raat',         Deep Focus",
            "'3am debugging, slightly unhinged', Deep Focus",
            "'just a regular tuesday',          Good Vibes Only",
    })
    void picksAMixThatFitsTheMood(String mood, String expectedName) {
        assertThat(fallbacks.pick(mood).name()).isEqualTo(expectedName);
    }

    @Test
    void everyMixHasAValidTrackCount() {
        for (String mood : new String[] {"rain", "party", "study", "anything"}) {
            GeneratedPlaylist p = fallbacks.pick(mood);
            assertThat(p.tracks()).as(p.name()).hasSizeBetween(8, 15).doesNotHaveDuplicates();
            assertThat(p.description()).isNotBlank();
        }
    }
}
