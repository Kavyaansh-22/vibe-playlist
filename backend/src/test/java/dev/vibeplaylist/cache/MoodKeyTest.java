package dev.vibeplaylist.cache;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
        assertThat(MoodKey.of(a)).isEqualTo(MoodKey.of(b));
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
        assertThat(MoodKey.of(a)).isNotEqualTo(MoodKey.of(b));
    }

    @Test
    void hashIsTheSha256OfTheNormalizedMood() {
        MoodKey key = MoodKey.of("  ABC! ");

        assertThat(key.normalized()).isEqualTo("abc");
        // Published SHA-256 test vector for "abc"
        assertThat(key.hash()).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
