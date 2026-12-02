package dev.vibeplaylist.card;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Keeps the most recently used values and forgets the least recently used one when full.
 *
 * <p>A LinkedHashMap is a hash map plus a doubly linked list. In access order, each get moves
 * its entry to the end of the list, so the front is always the least recently used: O(1) for
 * both lookup and eviction.
 *
 * <p>shortcut: loading happens outside the lock, so two simultaneous first requests both load.
 */
public class LruCache<K, V> {

    private final Map<K, V> entries;

    public LruCache(int capacity) {
        this.entries = new LinkedHashMap<>(16, 0.75f, true) { // true = access order
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > capacity;
            }
        };
    }

    public V get(K key, Supplier<V> load) {
        synchronized (entries) { // even a read reorders the list, so reads need the lock too
            V value = entries.get(key);
            if (value != null) {
                return value;
            }
        }
        V loaded = load.get();
        synchronized (entries) {
            entries.put(key, loaded);
        }
        return loaded;
    }
}
