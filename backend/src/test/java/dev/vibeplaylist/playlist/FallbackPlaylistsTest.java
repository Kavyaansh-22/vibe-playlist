package dev.vibeplaylist.playlist;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import dev.vibeplaylist.llm.GeneratedPlaylist;

class FallbackPlaylistsTest {

    private final FallbackPlaylists fallbacks = new FallbackPlaylists();

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({
            "'rainy Pune evening, chai',        Cozy & Calm",
            "'feeling low and nostalgic',       Cozy & Calm",
            "'Goa road trip with friends',      Turn It Up",
            "'GYM HYPE',                        Turn It Up",
            "'working out at the gym',          Turn It Up",
            "'need to work out today',          Turn It Up",
            "'work se thak gaya',               Deep Focus",
            "'exam ke pehle wali raat',         Deep Focus",
            "'3am debugging, slightly unhinged', Deep Focus",
            "'just a regular tuesday',          Good Vibes Only",
    })
    void picksAMixThatFitsTheMood(String mood, String expectedName) {
        assertThat(fallbacks.pick(mood, Set.of()).name()).isEqualTo(expectedName);
    }

    @Test
    void everyMixHasAValidTrackCount() {
        for (String mood : new String[] {"rain", "party", "study", "anything"}) {
            GeneratedPlaylist p = fallbacks.pick(mood, Set.of());
            assertThat(p.tracks()).as(p.name()).hasSizeBetween(8, 15).doesNotHaveDuplicates();
            assertThat(p.description()).isNotBlank();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"rain", "party", "study", "anything"})
    void oneLanguageNeverSharesSongsWithTheOther(String mood) {
        GeneratedPlaylist hindi = fallbacks.pick(mood, Set.of(SongLanguage.HINDI));
        GeneratedPlaylist english = fallbacks.pick(mood, Set.of(SongLanguage.ENGLISH));

        assertThat(hindi.name()).isEqualTo(english.name()); // same mix, different songs
        assertThat(hindi.tracks()).hasSizeBetween(8, 15).doesNotHaveDuplicates().doesNotContainAnyElementsOf(english.tracks());
        assertThat(english.tracks()).hasSizeBetween(8, 15).doesNotHaveDuplicates();
    }

    @Test
    void askingForBothGivesSongsInEachLanguage() {
        GeneratedPlaylist both = fallbacks.pick("rain", Set.of(SongLanguage.HINDI, SongLanguage.ENGLISH));

        assertThat(both.tracks()).hasSizeBetween(8, 15)
                .contains(new Track("Tum Se Hi", "Mohit Chauhan"), new Track("Riptide", "Vance Joy"));
    }
}
