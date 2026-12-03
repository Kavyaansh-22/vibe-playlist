package dev.vibeplaylist.card;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.vibeplaylist.playlist.PlaylistResponse;
import dev.vibeplaylist.playlist.PlaylistSource;
import dev.vibeplaylist.playlist.Track;

class CardRendererTest {

    private final CardRenderer renderer = new CardRenderer("https://vibe.example");

    private static PlaylistResponse playlist(String mood, String name, String title) {
        List<Track> tracks = IntStream.rangeClosed(1, 12).mapToObj(i -> new Track(title + " " + i, "Artist " + i)).toList();
        return new PlaylistResponse("aZ3kQ9xT", mood, name, "Rain on the window.", tracks, PlaylistSource.LLM, Instant.EPOCH);
    }

    private static PlaylistResponse normal() {
        return playlist("rainy Pune evening, chai", "Monsoon Chai", "Song");
    }

    private static boolean same(BufferedImage a, BufferedImage b) {
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
            }
        }
        return true;
    }

    /** Text is near-white; the background never is. */
    private static boolean hasTextIn(BufferedImage image, int x0, int y0, int x1, int y1) {
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int rgb = image.getRGB(x, y);
                if ((rgb >> 16 & 255) > 200 && (rgb >> 8 & 255) > 200 && (rgb & 255) > 200) return true;
            }
        }
        return false;
    }

    @Test
    void storyIsInstagramSizeAndPreviewIsLinkPreviewSize() {
        BufferedImage story = renderer.draw(normal(), CardFormat.STORY);
        BufferedImage preview = renderer.draw(normal(), CardFormat.PREVIEW);

        assertThat(List.of(story.getWidth(), story.getHeight())).containsExactly(1080, 1920);
        assertThat(List.of(preview.getWidth(), preview.getHeight())).containsExactly(1200, 630);
    }

    @ParameterizedTest
    @EnumSource(CardFormat.class)
    void nameMoodAndSongsAllAppear(CardFormat format) {
        BufferedImage card = renderer.draw(normal(), format);

        assertThat(same(card, renderer.draw(normal(), format))).as("same playlist, same card").isTrue();
        assertThat(same(card, renderer.draw(playlist("rainy Pune evening, chai", "Other", "Song"), format))).isFalse();
        assertThat(same(card, renderer.draw(playlist("gym", "Monsoon Chai", "Song"), format))).isFalse();
        assertThat(same(card, renderer.draw(playlist("rainy Pune evening, chai", "Monsoon Chai", "Tune"), format))).isFalse();
    }

    @ParameterizedTest
    @EnumSource(CardFormat.class)
    void theLongestAllowedTextStaysInsideTheCard(CardFormat format) {
        BufferedImage card = renderer.draw(playlist("M".repeat(200), "W".repeat(60), "W".repeat(150)), format);

        int w = card.getWidth(), h = card.getHeight();
        assertThat(hasTextIn(card, 100, 40, w - 100, h - 40)).as("text was drawn").isTrue();
        assertThat(hasTextIn(card, 0, 0, 60, h)).as("left margin").isFalse();
        assertThat(hasTextIn(card, w - 60, 0, w, h)).as("right margin").isFalse();
        assertThat(hasTextIn(card, 0, 0, w, 36)).as("top margin").isFalse();
        assertThat(hasTextIn(card, 0, h - 36, w, h)).as("bottom margin").isFalse();
    }

    @ParameterizedTest
    @EnumSource(CardFormat.class)
    void emptyDescriptionAndFewSongsStillDraw(CardFormat format) {
        PlaylistResponse tiny = new PlaylistResponse("aZ3kQ9xT", "🔥", "🔥", "", List.of(new Track("🎵", "🎤")),
                PlaylistSource.LLM, Instant.EPOCH);

        assertThat(renderer.draw(tiny, format).getWidth()).isEqualTo(format.width);
    }

    @Test
    void hindiIsDrawableAndLettersNoFontHasAreLeftOut() {
        assertThat(CardRenderer.drawable("बारिश और chai, Señorita")).isEqualTo("बारिश और chai, Señorita");
        assertThat(CardRenderer.drawable("gym 🔥 hype")).isEqualTo("gym hype");
        assertThat(CardRenderer.drawable("a\tb\nc")).isEqualTo("a b c");
    }

    @Test
    void differentHindiWordsLookDifferent() { // missing letters would all draw as the same empty box
        assertThat(same(renderer.draw(playlist("दिन", "N", "S"), CardFormat.STORY),
                renderer.draw(playlist("दान", "N", "S"), CardFormat.STORY))).isFalse();
    }

    /** Pixels close to the site's orange, #ff7a38. */
    private static int orangePixels(BufferedImage image, int x0, int y0, int x1, int y1) {
        int count = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int rgb = image.getRGB(x, y);
                if (Math.abs((rgb >> 16 & 255) - 0xff) < 12 && Math.abs((rgb >> 8 & 255) - 0x7a) < 12 && Math.abs((rgb & 255) - 0x38) < 12) count++;
            }
        }
        return count;
    }

    @Test
    void storyKeepsTextClearOfInstagramsTopAndBottomBars() { // the profile row and the reply bar cover these
        BufferedImage card = renderer.draw(playlist("M".repeat(200), "W".repeat(60), "W".repeat(150)), CardFormat.STORY);

        assertThat(hasTextIn(card, 0, 0, 1080, 250)).as("under the profile row").isFalse();
        assertThat(hasTextIn(card, 0, 1680, 1080, 1920)).as("under the reply bar").isFalse();
    }

    @Test
    void storyShowsTheOrangeRecordFromTheSite() {
        BufferedImage card = renderer.draw(normal(), CardFormat.STORY);

        // a solid orange disc, not just a glow: at least a quarter of a 560px circle's area
        assertThat(orangePixels(card, 60, 250, 760, 1000)).isGreaterThan(60_000);
    }

    @Test
    void songsThatDontFitAreCounted() {
        assertThat(CardRenderer.more(12, 5)).isEqualTo("+7 more songs");
        assertThat(CardRenderer.more(6, 5)).isEqualTo("+1 more song");
        assertThat(CardRenderer.more(5, 5)).isEmpty();
    }
}
