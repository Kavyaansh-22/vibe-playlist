package dev.vibeplaylist.cache;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.vibeplaylist.playlist.SongLanguage;

class MoodKeyTest {

    @ParameterizedTest(name = "[{0}] == [{1}]")
    @CsvSource({
            "'Rainy Pune evening, chai', '  rainy   PUNE evening chai!! '", // case, spacing, punctuation
            "'late-night drive',         'late night drive'",
            "'don''t stop',              'dont stop'",                       // straight apostrophe
            "'don’t stop',               'dont stop'",                       // curly apostrophe (phone keyboards)
            "'3AM',                      '３ＡＭ'",                            // full-width characters
            "'बारिश और चाय!',             'बारिश  और चाय'",
    })
    void sameMoodTypedDifferentlySharesAKey(String a, String b) {
        assertThat(MoodKey.of(a, Set.of())).isEqualTo(MoodKey.of(b, Set.of()));
    }

    @ParameterizedTest(name = "[{0}] != [{1}]")
    @CsvSource({
            "happy,      sad",
            "'sad',      'not sad'",
            "'दिन',       'दान'",        // Hindi vowel signs are combining marks, not punctuation
            "🔥,         😭",
            "'???',      '...'",        // nothing but punctuation: must not all collapse to one key
            "'c vibes',  'c++ vibes'",
            "'now here', 'nowhere'",
    })
    void differentMoodsGetDifferentKeys(String a, String b) {
        assertThat(MoodKey.of(a, Set.of())).isNotEqualTo(MoodKey.of(b, Set.of()));
    }

    @Test
    void hashIsTheSha256OfTheNormalizedMood() {
        MoodKey key = MoodKey.of("  ABC! ", Set.of());

        assertThat(key.normalized()).isEqualTo("abc [ANY]");
        // printf "abc [ANY]" | shasum -a 256
        assertThat(key.hash()).isEqualTo("1bcc49f4cd42a778a764dad7e8e8f7d3f23094851fb121404ea050572a31459b");
    }

    @Test
    void eachLanguageChoiceGetsItsOwnKey() {
        assertThat(Stream.of(Set.<SongLanguage>of(), Set.of(SongLanguage.HINDI), Set.of(SongLanguage.ENGLISH),
                        Set.of(SongLanguage.HINDI, SongLanguage.ENGLISH))
                .map(languages -> MoodKey.of("rainy chai", languages).hash()))
                .doesNotHaveDuplicates();
    }

    @Test
    void orderOfLanguagesDoesNotMatter() {
        Set<SongLanguage> hindiFirst = new LinkedHashSet<>(List.of(SongLanguage.HINDI, SongLanguage.ENGLISH));
        Set<SongLanguage> englishFirst = new LinkedHashSet<>(List.of(SongLanguage.ENGLISH, SongLanguage.HINDI));

        assertThat(MoodKey.of("rainy chai", hindiFirst)).isEqualTo(MoodKey.of("rainy chai", englishFirst));
    }

    @Test
    void typingALanguageIsNotTheSameAsChoosingIt() {
        assertThat(MoodKey.of("rainy chai [HINDI]", Set.of()))
                .isNotEqualTo(MoodKey.of("rainy chai", Set.of(SongLanguage.HINDI)));
    }
}
