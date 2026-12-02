package dev.vibeplaylist.song;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.vibeplaylist.playlist.Track;

/** Right-hand sides are real iTunes results (India store, December 2026) except where noted. */
class SongMatcherTest {

    @ParameterizedTest(name = "{0} / {1} == {2} / {3}")
    @CsvSource(delimiter = '|', value = {
            "Kun Faya Kun           | A.R. Rahman       | Kun Faya Kun (From \"Rockstar\") | A.R. Rahman, Javed Ali & Mohit Chauhan",
            "Kun Faya Kun           | AR Rahman         | Kun Faya Kun              | A.R. Rahman, Javed Ali & Mohit Chauhan",
            "Ilahi                  | Arijit Singh      | Ilahi                     | Pritam & Arijit Singh",
            "Aashayein              | KK                | Aashayein (Lofi Mix)      | KK & Salim Merchant",
            "Lag Ja Gale            | Lata Mangeshkar   | Lag Ja Gale Se Phir       | Lata Mangeshkar",
            "Senorita               | Farhan Akhtar     | Señorita                  | Farhan Akhtar, Hrithik Roshan, Abhay Deol & Maria Del Mar Fernandez",
            "Kho Gaye Hum Kahan     | Prateek Kuhad     | Kho Gaye Hum Kahan - Jasleen Royal Vocals Only | Jasleen Royal & Prateek Kuhad",
            "cold/mess              | Prateek Kuhad     | Cold / Mess (Audiotree Live) | Prateek Kuhad",
            "Can't Stop the Feeling! | Justin Timberlake | CAN'T STOP THE FEELING!  | Justin Timberlake",
            "Can’t Stop the Feeling | Justin Timberlake | CAN'T STOP THE FEELING!   | Justin Timberlake",
            "Titanium ft. Sia       | David Guetta      | Titanium (feat. Sia)      | David Guetta",
            "Lean On                | Major Lazer & DJ Snake feat. MØ | Lean On (feat. DJ Snake & MØ) | Major Lazer",
            "Walking on Sunshine    | Katrina & The Waves | Walking On Sunshine     | Katrina and the Waves",
            "Here Comes the Sun     | Beatles           | Here Comes the Sun (2019 Mix) | The Beatles",
            "Ghungroo               | Vishal-Shekhar    | Ghungroo (From \"War\")   | Arijit Singh, Shilpa Rao & Vishal & Shekhar",
    })
    void sameSongWrittenDifferentlyMatches(String title, String artist, String foundTitle, String foundArtist) {
        assertThat(SongMatcher.matches(new Track(title, artist), foundTitle, foundArtist)).isTrue();
    }

    @ParameterizedTest(name = "{0} / {1} != {2} / {3}")
    @CsvSource(delimiter = '|', value = {
            "Bloom                  | The Paper Kites   | Bloom (Instrumental)      | Guitar Tribute Players",
            "Bloom                  | The Paper Kites   | When the Lavender Blooms  | The Paper Kites",
            "Holocene               | Bon Iver          | Skinny Love               | Bon Iver",
            "Night Owl              | Galimatias        | Make You Feel My Love     | Bob Dylan",
            "Purple Elephant Monsoon | Coldplay         | 世界の終わり                | thee michelle gun elephant",
            "Blinding Lights        | Lata Mangeshkar   | Blinding Lights           | The Weeknd", // invented pairing
            "Yellow                 | Coldplay          | Yellowstone               | Coldplay",   // invented: whole words only
    })
    void differentSongDoesNotMatch(String title, String artist, String foundTitle, String foundArtist) {
        assertThat(SongMatcher.matches(new Track(title, artist), foundTitle, foundArtist)).isFalse();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Yellow      | Coldplay | yellow        | COLDPLAY",
            "Señorita    | Farhan   | Senorita      | Farhan",
            "तुम से ही     | मोहित    | तुम से ही       | मोहित",
    })
    void sameSongSharesAKey(String title, String artist, String otherTitle, String otherArtist) {
        assertThat(SongMatcher.key(new Track(title, artist))).isEqualTo(SongMatcher.key(new Track(otherTitle, otherArtist)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Yellow      | Coldplay | Yellow        | Someone Else",
            "Yellow      | Coldplay | Fix You       | Coldplay",
            "दिन          | मोहित    | दान           | मोहित", // Hindi vowel signs carry meaning
    })
    void differentSongsHaveDifferentKeys(String title, String artist, String otherTitle, String otherArtist) {
        assertThat(SongMatcher.key(new Track(title, artist))).isNotEqualTo(SongMatcher.key(new Track(otherTitle, otherArtist)));
    }
}
