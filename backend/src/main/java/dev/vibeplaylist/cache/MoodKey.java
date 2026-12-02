package dev.vibeplaylist.cache;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import dev.vibeplaylist.playlist.SongLanguage;

/**
 * Cache key for a mood: the mood with typing differences removed, plus its SHA-256.
 * "Rainy evening, chai" and " rainy  EVENING chai!! " get the same key.
 */
public record MoodKey(String normalized, String hash) {

    public static MoodKey of(String mood, Set<SongLanguage> languages) {
        String folded = Normalizer.normalize(mood, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).strip();
        String normalized = folded
                .replaceAll("['’]", "")      // don't -> dont
                .replaceAll("\\p{P}+", " ")  // punctuation only: emoji and Hindi vowel signs carry meaning, so they stay
                .replaceAll("\\s+", " ")
                .strip();
        if (normalized.isEmpty()) {
            normalized = folded; // "???" and "..." must not share one empty key
        }
        // The same mood in another language is another playlist. Square brackets can't clash with a typed
        // mood: they are punctuation, and letters are lowercase by now while these names are not.
        String choice = languages.isEmpty() ? "ANY"
                : languages.stream().sorted().map(Enum::name).collect(Collectors.joining("+"));
        normalized += " [" + choice + "]";
        return new MoodKey(normalized, sha256(normalized));
    }

    private static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Java runtime must ship SHA-256
        }
    }
}
