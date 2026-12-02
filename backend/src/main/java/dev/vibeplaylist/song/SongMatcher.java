package dev.vibeplaylist.song;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import dev.vibeplaylist.playlist.Track;

/**
 * Decides whether a catalogue result is the song we asked for. Catalogues add extras to
 * titles ("(From "Rockstar")") and list artists as groups ("Pritam &amp; Arijit Singh"),
 * so this compares the plain title and looks for one shared artist.
 */
public final class SongMatcher {

    private static final Pattern EXTRAS = Pattern.compile(
            "\\([^)]*\\)|\\[[^]]*]|\\s-\\s.*|\\s(?:feat|ft)\\b.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern ARTIST_SEPARATOR = Pattern.compile(
            ",|&|/|\\s(?:and|feat|ft|x)\\b\\.?", Pattern.CASE_INSENSITIVE);

    private SongMatcher() {}

    public static boolean matches(Track wanted, String title, String artist) {
        return sameTitle(plainTitle(wanted.title()), plainTitle(title)) && shareAnArtist(wanted.artist(), artist);
    }

    /** One spelling per song, for remembering the ones already confirmed. */
    static String key(Track track) {
        return plain(track.title()) + "|" + plain(track.artist());
    }

    /** Equal, or one is the start of the other on a word boundary ("Lag Ja Gale" / "Lag Ja Gale Se Phir"). */
    private static boolean sameTitle(String a, String b) {
        return (a + " ").startsWith(b + " ") || (b + " ").startsWith(a + " ");
    }

    private static boolean shareAnArtist(String wanted, String found) {
        return containsWords(wanted, found) || containsWords(found, wanted)
                || names(wanted).stream().anyMatch(name -> containsWords(found, name)
                        || names(found).stream().anyMatch(other -> containsWords(name, other) || sameLetters(name, other)));
    }

    private static List<String> names(String artists) {
        return Arrays.stream(ARTIST_SEPARATOR.split(artists)).filter(name -> !plain(name).isEmpty()).toList();
    }

    private static boolean containsWords(String text, String part) {
        return (" " + plain(text) + " ").contains(" " + plain(part) + " ");
    }

    /** "AR Rahman" and "A.R. Rahman" */
    private static boolean sameLetters(String a, String b) {
        return plain(a).replace(" ", "").equals(plain(b).replace(" ", ""));
    }

    private static String plainTitle(String title) {
        String withoutExtras = plain(EXTRAS.matcher(title).replaceAll(" "));
        return withoutExtras.isEmpty() ? plain(title) : withoutExtras;
    }

    private static String plain(String text) {
        String plain = Normalizer.normalize(text, Normalizer.Form.NFKD)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[\\u0300-\\u036f'’]", "")       // Latin accents and apostrophes; Hindi vowel signs stay
                .replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ")
                .replaceAll("\\band\\b", " ")                // "Katrina & ..." vs "Katrina and ..."
                .replaceAll("\\s+", " ")
                .strip();
        return plain.isEmpty() ? text.strip() : plain;
    }
}
