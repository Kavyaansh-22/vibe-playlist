package dev.vibeplaylist.card;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class LruCacheTest {

    private final LruCache<String, String> cache = new LruCache<>(2);
    private final List<String> loads = new ArrayList<>();

    private String get(String key) {
        return cache.get(key, () -> {
            loads.add(key);
            return key.toUpperCase();
        });
    }

    @Test
    void loadsOnceThenRemembers() {
        assertThat(get("a")).isEqualTo("A");
        assertThat(get("a")).isEqualTo("A");
        assertThat(loads).containsExactly("a");
    }

    @Test
    void forgetsTheLeastRecentlyUsedNotTheOldest() {
        get("a");
        get("b");
        get("a"); // "a" is older than "b" but used more recently
        get("c"); // full: drops "b"

        loads.clear();
        get("a");
        get("c");
        assertThat(loads).isEmpty();
        get("b");
        assertThat(loads).containsExactly("b");
    }
}
