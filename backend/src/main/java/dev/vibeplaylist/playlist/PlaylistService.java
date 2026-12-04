package dev.vibeplaylist.playlist;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vibeplaylist.cache.PlaylistCache;
import dev.vibeplaylist.llm.GeneratedPlaylist;
import dev.vibeplaylist.llm.LlmException;
import dev.vibeplaylist.llm.PlaylistGenerator;
import dev.vibeplaylist.llm.PlaylistParser;
import dev.vibeplaylist.quota.QuotaService;
import dev.vibeplaylist.quota.Reservation;
import dev.vibeplaylist.song.SongChecker;

@Service
public class PlaylistService {

    private static final Logger log = LoggerFactory.getLogger(PlaylistService.class);

    private final PlaylistGenerator generator;
    private final FallbackPlaylists fallbacks;
    private final PlaylistRepository repository;
    private final SlugGenerator slugs;
    private final QuotaService quota;
    private final PlaylistCache cache;
    private final SongChecker songs;

    // Spring sees this constructor and passes in the matching beans ("dependency injection").
    public PlaylistService(PlaylistGenerator generator, FallbackPlaylists fallbacks,
                           PlaylistRepository repository, SlugGenerator slugs, QuotaService quota,
                           PlaylistCache cache, SongChecker songs) {
        this.generator = generator;
        this.fallbacks = fallbacks;
        this.repository = repository;
        this.slugs = slugs;
        this.quota = quota;
        this.cache = cache;
        this.songs = songs;
    }

    /**
     * Deliberately NOT @Transactional: the LLM call takes seconds, and holding a
     * DB connection that long would starve other requests. save() opens its own short transaction.
     */
    public PlaylistResponse create(String mood, Set<SongLanguage> languages, String guestId, Device device) {
        String cleanMood = mood.strip();

        // A cached mood costs no LLM call, so it costs no quota either.
        Optional<GeneratedPlaylist> cached = cache.find(cleanMood, languages)
                .flatMap(playlist -> recheck(cleanMood, languages, playlist));
        if (cached.isPresent()) {
            return save(cleanMood, cached.get(), PlaylistSource.LLM, guestId, device);
        }

        Generated made = generate(cleanMood, languages, guestId);
        if (made.source() == PlaylistSource.LLM) { // never a fallback: the next try should reach Gemini again
            cache.put(cleanMood, languages, made.playlist());
        }
        return save(cleanMood, made.playlist(), made.source(), guestId, device);
    }

    /**
     * One playlist for several moods (one numbered line each), paid for by the host. Not cached:
     * the same group rarely comes back, and regenerating should give something new.
     */
    public PlaylistResponse createForGroup(String moods, String label, Set<SongLanguage> languages, String hostGuestId,
                                           Device device) {
        Generated made = generate(moods, languages, hostGuestId);
        return save(label, made.playlist(), made.source(), hostGuestId, device);
    }

    private record Generated(GeneratedPlaylist playlist, PlaylistSource source) {}

    private Generated generate(String mood, Set<SongLanguage> languages, String guestId) {
        // Take a quota slot first (throws 429 if none left), give it back unless the LLM delivered.
        Reservation reservation = quota.reserve(guestId);
        try {
            return new Generated(generator.generate(mood, languages), PlaylistSource.LLM); // already retried inside
        } catch (LlmException e) {
            quota.release(reservation); // a fallback mix costs nothing
            log.warn("LLM failed, serving fallback playlist (retryable={}): {}", e.isRetryable(), e.getMessage());
            return new Generated(fallbacks.pick(mood, languages), PlaylistSource.FALLBACK);
        } catch (RuntimeException e) {
            quota.release(reservation); // unexpected error: the user got nothing, so don't charge them
            throw e;
        }
    }

    /**
     * Some songs may have been cached unchecked (Apple's limit was used up at the time), so check again;
     * confirmed songs cost nothing. Empty if too few are real, which makes a new playlist.
     */
    private Optional<GeneratedPlaylist> recheck(String mood, Set<SongLanguage> languages, GeneratedPlaylist cached) {
        List<Track> real = songs.dropMissing(cached.tracks());
        if (real.size() < PlaylistParser.MIN_TRACKS) {
            return Optional.empty();
        }
        GeneratedPlaylist checked = new GeneratedPlaylist(cached.name(), cached.description(), real);
        if (!checked.equals(cached)) {
            cache.put(mood, languages, checked);
        }
        return Optional.of(checked);
    }

    /** Every request gets its own row and share link, even when the songs came from the cache. */
    private PlaylistResponse save(String mood, GeneratedPlaylist generated, PlaylistSource source, String guestId, Device device) {
        String slug;
        do {
            slug = slugs.next();
        } while (repository.existsBySlug(slug)); // a clash is ~impossible; the UNIQUE constraint is the real guard

        Playlist saved = repository.save(new Playlist(
                slug, mood, generated.name(), generated.description(), generated.tracks(), source, guestId, device));
        return PlaylistResponse.from(saved);
    }

    /** readOnly transaction keeps the session open while the lazily loaded tracks are read. */
    @Transactional(readOnly = true)
    public PlaylistResponse get(String slug) {
        return repository.findBySlug(slug)
                .map(PlaylistResponse::from)
                .orElseThrow(PlaylistNotFoundException::new);
    }
}
