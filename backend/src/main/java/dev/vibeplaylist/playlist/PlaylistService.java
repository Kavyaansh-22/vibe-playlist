package dev.vibeplaylist.playlist;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vibeplaylist.llm.GeneratedPlaylist;
import dev.vibeplaylist.llm.PlaylistGenerator;

@Service
public class PlaylistService {

    private final PlaylistGenerator generator;
    private final PlaylistRepository repository;
    private final SlugGenerator slugs;

    // Spring sees this constructor and passes in the matching beans ("dependency injection").
    public PlaylistService(PlaylistGenerator generator, PlaylistRepository repository, SlugGenerator slugs) {
        this.generator = generator;
        this.repository = repository;
        this.slugs = slugs;
    }

    /**
     * Deliberately NOT @Transactional: the LLM call takes seconds, and holding a
     * DB connection that long would starve other requests. save() opens its own short transaction.
     */
    public PlaylistResponse create(String mood) {
        String cleanMood = mood.strip();
        GeneratedPlaylist generated = generator.generate(cleanMood);

        String slug;
        do {
            slug = slugs.next();
        } while (repository.existsBySlug(slug)); // a clash is ~impossible; the UNIQUE constraint is the real guard

        Playlist saved = repository.save(new Playlist(
                slug, cleanMood, generated.name(), generated.description(), generated.tracks()));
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
