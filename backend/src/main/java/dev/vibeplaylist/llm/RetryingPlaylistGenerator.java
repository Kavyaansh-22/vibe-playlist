package dev.vibeplaylist.llm;

import java.time.Duration;
import java.util.Set;

import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

import dev.vibeplaylist.playlist.SongLanguage;

/**
 * Wraps another generator and retries failures marked retryable, waiting longer
 * each time (exponential backoff): e.g. 500ms, then ~1s, then give up.
 * This is the decorator pattern: same interface, extra behaviour, no change to Gemini code.
 */
public class RetryingPlaylistGenerator implements PlaylistGenerator {

    private final PlaylistGenerator delegate;
    private final RetryTemplate retryTemplate;

    public RetryingPlaylistGenerator(PlaylistGenerator delegate, int maxRetries, Duration initialDelay) {
        this.delegate = delegate;
        this.retryTemplate = new RetryTemplate(RetryPolicy.builder()
                .maxRetries(maxRetries)
                .delay(initialDelay)
                .multiplier(2)                          // each wait doubles
                .jitter(initialDelay.dividedBy(4))      // small random spread so many clients don't retry in lockstep
                .predicate(e -> e instanceof LlmException llm && llm.isRetryable())
                .build());
    }

    @Override
    public GeneratedPlaylist generate(String mood, Set<SongLanguage> languages) {
        try {
            return retryTemplate.execute(() -> delegate.generate(mood, languages));
        } catch (RetryException e) {
            // Out of retries (or not retryable): surface the real last error, not Spring's wrapper.
            if (e.getLastException() instanceof LlmException llm) {
                throw llm;
            }
            throw new LlmException("Playlist generation failed", false, e.getLastException());
        }
    }
}
