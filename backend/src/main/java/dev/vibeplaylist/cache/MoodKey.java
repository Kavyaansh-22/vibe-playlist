package dev.vibeplaylist.cache;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Cache key for a mood: the mood with typing differences removed, plus its SHA-256.
 * "Rainy evening, chai" and " rainy  EVENING chai!! " get the same key.
 */
public record MoodKey(String normalized, String hash) {

    public static MoodKey of(String mood) {
        String folded = Normalizer.normalize(mood, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).strip();
        String normalized = folded
                .replaceAll("['’]", "")      // don't -> dont
                .replaceAll("\\p{P}+", " ")  // punctuation only: emoji and Hindi vowel signs carry meaning, so they stay
                .replaceAll("\\s+", " ")
                .strip();
        if (normalized.isEmpty()) {
            normalized = folded; // "???" and "..." must not share one empty key
        }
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
