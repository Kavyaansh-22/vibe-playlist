package dev.vibeplaylist.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.vibeplaylist.playlist.SongLanguage;
import dev.vibeplaylist.playlist.Track;

class RetryingPlaylistGeneratorTest {

    private static final GeneratedPlaylist PLAYLIST =
            new GeneratedPlaylist("Name", "Desc", List.of(new Track("Song", "Artist")));

    /** A real stand-in generator that plays back scripted outcomes and counts calls. */
    private static final class ScriptedGenerator implements PlaylistGenerator {
        private final Deque<Object> outcomes = new ArrayDeque<>();
        int calls;
        Set<SongLanguage> languages;

        ScriptedGenerator then(Object outcome) {
            outcomes.add(outcome);
            return this;
        }

        @Override
        public GeneratedPlaylist generate(String mood, Set<SongLanguage> languages) {
            calls++;
            this.languages = languages;
            Object next = outcomes.poll();
            if (next instanceof RuntimeException e) throw e;
            return (GeneratedPlaylist) next;
        }
    }

    private static RetryingPlaylistGenerator retrying(PlaylistGenerator delegate) {
        return new RetryingPlaylistGenerator(delegate, 2, Duration.ofMillis(1)); // 1 try + 2 retries
    }

    private static LlmException transientError() {
        return new LlmException("Gemini overloaded", true);
    }

    @Test
    void transientFailureIsRetriedUntilItSucceeds() {
        ScriptedGenerator delegate = new ScriptedGenerator().then(transientError()).then(transientError()).then(PLAYLIST);

        assertThat(retrying(delegate).generate("mood", Set.of())).isSameAs(PLAYLIST);
        assertThat(delegate.calls).isEqualTo(3);
    }

    @Test
    void givesUpAfterMaxRetriesWithTheLastError() {
        LlmException last = new LlmException("still overloaded", true);
        ScriptedGenerator delegate = new ScriptedGenerator().then(transientError()).then(transientError()).then(last).then(PLAYLIST);

        assertThatThrownBy(() -> retrying(delegate).generate("mood", Set.of())).isSameAs(last);
        assertThat(delegate.calls).isEqualTo(3);
    }

    @Test
    void permanentFailureIsNotRetried() {
        LlmException permanent = new LlmException("API key rejected", false);
        ScriptedGenerator delegate = new ScriptedGenerator().then(permanent).then(PLAYLIST);

        assertThatThrownBy(() -> retrying(delegate).generate("mood", Set.of())).isSameAs(permanent);
        assertThat(delegate.calls).isEqualTo(1);
    }

    @Test
    void successOnFirstTryCallsOnce() {
        ScriptedGenerator delegate = new ScriptedGenerator().then(PLAYLIST);

        assertThat(retrying(delegate).generate("mood", Set.of())).isSameAs(PLAYLIST);
        assertThat(delegate.calls).isEqualTo(1);
    }

    @Test
    void languagesReachTheWrappedGenerator() {
        ScriptedGenerator delegate = new ScriptedGenerator().then(PLAYLIST);

        retrying(delegate).generate("mood", Set.of(SongLanguage.HINDI));

        assertThat(delegate.languages).containsExactly(SongLanguage.HINDI);
    }
}
