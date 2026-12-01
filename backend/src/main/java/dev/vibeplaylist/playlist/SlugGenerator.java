package dev.vibeplaylist.playlist;

import java.security.SecureRandom;

import org.springframework.stereotype.Component;

/**
 * Short public IDs for share links, e.g. /p/aZ3kQ9xT.
 * 62^8 ≈ 218 trillion combinations, so guessing other people's links is impractical.
 */
@Component
public class SlugGenerator {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int LENGTH = 8;

    // SecureRandom, not Random: Random's output can be predicted from earlier values.
    private final SecureRandom random = new SecureRandom();

    public String next() {
        StringBuilder sb = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
