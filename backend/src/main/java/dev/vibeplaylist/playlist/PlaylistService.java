package dev.vibeplaylist.playlist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vibeplaylist.llm.GeneratedPlaylist;
import dev.vibeplaylist.llm.LlmException;
import dev.vibeplaylist.llm.PlaylistGenerator;
import dev.vibeplaylist.quota.QuotaService;
import dev.vibeplaylist.quota.Reservation;

@Service
public class PlaylistService {

    private static final Logger log = LoggerFactory.getLogger(PlaylistService.class);

    private final PlaylistGenerator generator;
    private final FallbackPlaylists fallbacks;
    private final PlaylistRepository repository;
    private final SlugGenerator slugs;
    private final QuotaService quota;

    // Spring sees this constructor and passes in the matching beans ("dependency injection").
    public PlaylistService(PlaylistGenerator generator, FallbackPlaylists fallbacks,
                           PlaylistRepository repository, SlugGenerator slugs, QuotaService quota) {
        this.generator = generator;
        this.fallbacks = fallbacks;
        this.repository = repository;
        this.slugs = slugs;
        this.quota = quota;
    }

    /**
     * Deliberately NOT @Transactional: the LLM call takes seconds, and holding a
     * DB connection that long would starve other requests. save() opens its own short transaction.
     */
    public PlaylistResponse create(String mood, String guestId) {
        String cleanMood = mood.strip();

        // Take a quota slot first (throws 429 if none left), give it back unless the LLM delivered.
        Reservation reservation = quota.reserve(guestId);
        GeneratedPlaylist generated;
        PlaylistSource source;
        try {
            generated = generator.generate(cleanMood); // already retried inside if the failure was transient
            source = PlaylistSource.LLM;
        } catch (LlmException e) {
            quota.release(reservation); // a fallback mix costs nothing
            log.warn("LLM failed, serving fallback playlist (retryable={}): {}", e.isRetryable(), e.getMessage());
            generated = fallbacks.pick(cleanMood);
            source = PlaylistSource.FALLBACK;
        } catch (RuntimeException e) {
            quota.release(reservation); // unexpected error: the user got nothing, so don't charge them
            throw e;
        }

        String slug;
        do {
            slug = slugs.next();
        } while (repository.existsBySlug(slug)); // a clash is ~impossible; the UNIQUE constraint is the real guard

        Playlist saved = repository.save(new Playlist(
                slug, cleanMood, generated.name(), generated.description(), generated.tracks(), source));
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
