package dev.vibeplaylist.card;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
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
    private static final Color BACKGROUND = new Color(0x0e0e10);
    private static final Color ORANGE = new Color(0xff7a38);
    private static final Color ON_ORANGE = new Color(0x1a0e02);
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

    /**
     * The site's hero as a record sleeve: the mood on an orange disc, a vinyl over it, the name in
     * big type across both, then the first songs. Text stays between y 250 and 1680, clear of
     * Instagram's profile row and reply bar.
     */
    private void story(Graphics2D g, PlaylistResponse p) {
        int x = 80, width = 1080 - 2 * x;
        text(g, "VIBE PLAYLIST", MONO, 30, ORANGE, x, 262, width, 1);

        // the record: orange disc on the left, vinyl overlapping it on the right
        int r = 290, cy = 640;
        disc(g, 380, cy, r, ORANGE);
        disc(g, 700, cy, r + 8, BACKGROUND); // the thin gap between them, as on the site
        vinyl(g, 700, cy, r);
        text(g, p.mood(), SANS, 36, ON_ORANGE, 140, cy - 170, 250, 5);

        float y = title(g, p.name(), 120, 72, x, 870, width, 3);

        int shown = Math.min(p.tracks().size(), Math.max(1, (int) ((1520 - y - 48) / 104)));
        float row = y + 48;
        for (int i = 0; i < shown; i++) {
            Track song = p.tracks().get(i);
            text(g, String.format("%02d", i + 1), MONO, 30, ORANGE, x, row + 6, 70, 1);
            text(g, song.title(), SANS, 40, INK, x + 80, row, width - 80, 1);
            text(g, song.artist(), SANS, 30, MUTED, x + 80, row + 50, width - 80, 1);
            row += 104;
        }
        text(g, more(p.tracks().size(), shown), SANS, 30, MUTED, x + 80, row, width - 80, 1);
        text(g, link + "/p/" + p.slug(), MONO, 30, ORANGE, x, 1612, width, 1);
    }

    private static void disc(Graphics2D g, int cx, int cy, int r, Color color) {
        g.setColor(color);
        g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
    }

    /** Dark grooves with a grey label and a hole, like the vinyl on the home page. */
    private static void vinyl(Graphics2D g, int cx, int cy, int r) {
        disc(g, cx, cy, r, new Color(0x1c1c1e));
        g.setPaint(new RadialGradientPaint(cx - r * 0.4f, cy - r * 0.5f, r * 1.2f, new float[] {0, 1},
                new Color[] {new Color(255, 255, 255, 46), new Color(255, 255, 255, 0)}));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
        g.setColor(new Color(0, 0, 0, 90));
        for (int groove = r - 12; groove > r * 0.36; groove -= 7) {
            g.draw(new Ellipse2D.Float(cx - groove, cy - groove, 2 * groove, 2 * groove));
        }
        disc(g, cx, cy, (int) (r * 0.3), new Color(0x8d8d8d));
        disc(g, cx, cy, (int) (r * 0.3) - 6, new Color(0x6f6f6f));
        disc(g, cx, cy, 12, BACKGROUND);
    }

    /** "+7 more songs" under the list, or nothing when every song is on the card. */
    static String more(int total, int shown) {
        int rest = total - shown;
        return rest <= 0 ? "" : "+" + rest + (rest == 1 ? " more song" : " more songs");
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
        if (f == CardFormat.STORY) {
            glow(g, f, f.width * 0.35f, f.height * 0.33f, f.width * 0.75f, EMBER, 70);
            return;
        }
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
