package dev.vibeplaylist.playlist;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class SlugGeneratorTest {

    private final SlugGenerator generator = new SlugGenerator();

    @Test
    void slugIsEightUrlSafeCharacters() {
        for (int i = 0; i < 1_000; i++) {
            assertThat(generator.next()).matches("[A-Za-z0-9]{8}");
        }
    }

    @Test
    void slugsDoNotRepeat() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            seen.add(generator.next());
        }
        assertThat(seen).hasSize(10_000);
    }
}
