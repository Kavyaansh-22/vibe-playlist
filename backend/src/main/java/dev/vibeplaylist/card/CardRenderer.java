package dev.vibeplaylist.card;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import dev.vibeplaylist.playlist.PlaylistResponse;
import dev.vibeplaylist.playlist.Track;

/** Draws a playlist as a picture with Java2D, the JDK's own drawing API. */
@Component
public class CardRenderer {

    // The look: near-black with an orange circle, like the site. Restyle here.
    private static final Color BACKGROUND = new Color(0x111111);
    private static final Color ORANGE = new Color(0xff9838);
    private static final Color EMBER = new Color(0xc94b12);
    private static final Color INK = Color.WHITE;
    private static final Color MUTED = new Color(0xb0b0b0);
    private static final Color HAIRLINE = new Color(255, 255, 255, 40);

    private static final Font DISPLAY = font("FunnelDisplay.ttf");
    private static final Font SANS = font("FunnelSans.ttf");
    private static final Font MONO = font("DMMono.ttf");
    private static final Font HINDI = font("NotoSansDevanagari.ttf");

    private final String link;

    public CardRenderer(@Value("${app.public-url}") String publicUrl) {
        this.link = publicUrl.replaceFirst("^https?://", "");
    }

    public BufferedImage draw(PlaylistResponse playlist, CardFormat format) {
        BufferedImage image = new BufferedImage(format.width, format.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            background(g, format);
            switch (format) {
                case STORY -> story(g, playlist);
                case PREVIEW -> preview(g, playlist);
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    private void story(Graphics2D g, PlaylistResponse p) {
        int x = 96, width = 1080 - 2 * x;
        text(g, "vibe playlist", MONO, 32, ORANGE, x, 130, width, 1);
        float y = title(g, p.name(), 124, 76, x, 230, width, 3);
        text(g, p.mood(), SANS, 44, MUTED, x, y + 28, width, 3);

        List<Track> songs = p.tracks().stream().limit(6).toList();
        float row = 1720 - songs.size() * 132;
        for (Track song : songs) {
            g.setColor(HAIRLINE);
            g.fillRect(x, (int) row, width, 2);
            text(g, song.title(), SANS, 42, INK, x, row + 20, width, 1);
            text(g, song.artist(), SANS, 32, MUTED, x, row + 72, width, 1);
            row += 132;
        }
        text(g, link + "/p/" + p.slug(), MONO, 30, ORANGE, x, 1780, width, 1);
    }

    private void preview(Graphics2D g, PlaylistResponse p) {
        int x = 80, width = 1200 - 2 * x;
        text(g, "vibe playlist", MONO, 26, ORANGE, x, 70, width, 1);
        float y = title(g, p.name(), 92, 56, x, 126, width, 2);
        text(g, p.mood(), SANS, 34, MUTED, x, y + 14, width, 2);
        String songs = p.tracks().stream().map(Track::title).collect(Collectors.joining("  /  "));
        text(g, songs, SANS, 30, INK, x, 456, width, 1);
        text(g, link + "/p/" + p.slug(), MONO, 26, ORANGE, x, 528, width, 1);
    }

    private static void background(Graphics2D g, CardFormat f) {
        g.setColor(BACKGROUND);
        g.fillRect(0, 0, f.width, f.height);
        glow(g, f, f.width * 0.95f, f.height * 0.02f, Math.max(f.width, f.height) * 0.62f, ORANGE, 120);
        glow(g, f, f.width * 0.05f, f.height * 0.30f, Math.max(f.width, f.height) * 0.50f, EMBER, 105);
        glow(g, f, f.width * 0.85f, f.height * 1.02f, Math.max(f.width, f.height) * 0.42f, EMBER, 90);
    }

    private static void glow(Graphics2D g, CardFormat f, float x, float y, float radius, Color color, int alpha) {
        Color strong = new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
        Color soft = new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha / 4);
        Color none = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);
        g.setPaint(new RadialGradientPaint(x, y, radius, new float[] {0, 0.5f, 1}, new Color[] {strong, soft, none}));
        g.fillRect(0, 0, f.width, f.height);
    }

    /** The biggest size at which the title fits its lines, down to a minimum. */
    private static float title(Graphics2D g, String text, int size, int minSize, int x, float y, int width, int maxLines) {
        int fit = size;
        while (fit > minSize && !fits(g, text, DISPLAY.deriveFont((float) fit), width, maxLines)) {
            fit -= 4;
        }
        return text(g, text, DISPLAY, fit, INK, x, y, width, maxLines);
    }

    private static boolean fits(Graphics2D g, String text, Font font, int width, int maxLines) {
        List<String> lines = wrap(drawable(text), font, g.getFontRenderContext(), width, maxLines);
        return lines.isEmpty() || !lines.getLast().endsWith("…");
    }

    /** Draws wrapped text with its top at y and returns where it ends. */
    private static float text(Graphics2D g, String text, Font base, int size, Color color, int x, float y, int width, int maxLines) {
        Font font = base.deriveFont((float) size);
        g.setColor(color);
        for (String line : wrap(drawable(text), font, g.getFontRenderContext(), width, maxLines)) {
            TextLayout layout = new TextLayout(attributed(line, font).getIterator(), g.getFontRenderContext());
            layout.draw(g, x, y + size);
            y += size * 1.18f;
        }
        return y;
    }

    /** Splits text into lines that fit, ending the last one with "…" when there is more. */
    private static List<String> wrap(String text, Font font, FontRenderContext context, int width, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (text.isEmpty()) {
            return lines;
        }
        LineBreakMeasurer measurer = new LineBreakMeasurer(attributed(text, font).getIterator(), context);
        while (measurer.getPosition() < text.length()) {
            int start = measurer.getPosition();
            int end = measurer.nextOffset(width);
            measurer.setPosition(end);
            if (lines.size() == maxLines - 1 && end < text.length()) {
                lines.add(shorten(text.substring(start), end - start, font, context, width));
                return lines;
            }
            lines.add(text.substring(start, end));
        }
        return lines;
    }

    private static String shorten(String text, int length, Font font, FontRenderContext context, int width) {
        String line;
        do {
            line = text.substring(0, length).strip() + "…";
            length = text.offsetByCodePoints(length, length > 0 ? -1 : 0);
        } while (length > 0 && new TextLayout(attributed(line, font).getIterator(), context).getAdvance() > width);
        return line;
    }

    /** Uses the Hindi font for letters the main font doesn't have. */
    private static AttributedString attributed(String text, Font font) {
        AttributedString attributed = new AttributedString(text);
        attributed.addAttribute(TextAttribute.FONT, font);
        Font hindi = HINDI.deriveFont(font.getSize2D());
        for (int i = 0; i < text.length(); i++) {
            if (!font.canDisplay(text.charAt(i))) {
                attributed.addAttribute(TextAttribute.FONT, hindi, i, i + 1);
            }
        }
        return attributed;
    }

    /** One line of text with only letters our fonts have; emoji and the rest would draw as empty boxes. */
    static String drawable(String text) {
        return text.replaceAll("[\\s\\p{Cntrl}]+", " ")
                .codePoints()
                .filter(c -> SANS.canDisplay(c) || HINDI.canDisplay(c))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString()
                .replaceAll(" +", " ")
                .strip();
    }

    /** Bundled, not system fonts: a server often has none. */
    private static Font font(String file) {
        try (InputStream in = CardRenderer.class.getResourceAsStream("/fonts/" + file)) {
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (FontFormatException e) {
            throw new IllegalStateException("Bad font file " + file, e);
        }
    }
}
