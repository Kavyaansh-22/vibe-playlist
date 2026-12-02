package dev.vibeplaylist.card;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;

import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

import dev.vibeplaylist.playlist.PlaylistResponse;
import dev.vibeplaylist.playlist.PlaylistService;

/** Picture cards, and the share link whose tags make chat apps show one. */
@RestController
public class CardController {

    private record Key(String slug, CardFormat format) {}

    private final PlaylistService playlists;
    private final CardRenderer renderer;
    private final String publicUrl;
    private final LruCache<Key, byte[]> cards = new LruCache<>(32); // under ~1 MB each

    public CardController(PlaylistService playlists, CardRenderer renderer, @Value("${app.public-url}") String publicUrl) {
        this.playlists = playlists;
        this.renderer = renderer;
        this.publicUrl = publicUrl;
    }

    @GetMapping("/api/playlists/{slug}/card.png")
    public ResponseEntity<byte[]> story(@PathVariable String slug) {
        return png(slug, CardFormat.STORY);
    }

    @GetMapping("/api/playlists/{slug}/preview.png")
    public ResponseEntity<byte[]> preview(@PathVariable String slug) {
        return png(slug, CardFormat.PREVIEW);
    }

    /**
     * Playlists never change, so a card is drawn once and browsers may keep it for a day. "private"
     * because the response can set the guest cookie, which a shared cache must never hand to others.
     */
    private ResponseEntity<byte[]> png(String slug, CardFormat format) {
        byte[] png = cards.get(new Key(slug, format), () -> encode(renderer.draw(playlists.get(slug), format)));
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate())
                .eTag(DigestUtils.md5DigestAsHex(png)) // a repeat visit gets 304 Not Modified instead of the bytes
                .body(png);
    }

    private static byte[] encode(BufferedImage image) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /**
     * Chat apps read these Open Graph tags but don't run JavaScript, so the server writes them.
     * The plain list underneath is a placeholder until the real page in Phase 10.
     */
    @GetMapping(value = "/p/{slug}", produces = MediaType.TEXT_HTML_VALUE)
    public String sharePage(@PathVariable String slug) {
        PlaylistResponse p = playlists.get(slug);
        String songs = p.tracks().stream()
                .map(t -> "<li><a href=\"" + HtmlUtils.htmlEscape(t.spotifySearchUrl()) + "\" target=\"_blank\" rel=\"noopener noreferrer\">"
                        + HtmlUtils.htmlEscape(t.title() + " - " + t.artist()) + "</a></li>")
                .reduce("", String::concat);
        return """
                <!doctype html>
                <html lang="en">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>%1$s</title>
                <meta property="og:type" content="website">
                <meta property="og:title" content="%1$s">
                <meta property="og:description" content="%2$s">
                <meta property="og:url" content="%3$s/p/%4$s">
                <meta property="og:image" content="%3$s/api/playlists/%4$s/preview.png">
                <meta property="og:image:width" content="1200">
                <meta property="og:image:height" content="630">
                <meta name="twitter:card" content="summary_large_image">
                </head>
                <body><h1>%1$s</h1><p>%2$s</p><ol>%5$s</ol></body>
                </html>
                """.formatted(HtmlUtils.htmlEscape(p.name()), HtmlUtils.htmlEscape(p.description()),
                HtmlUtils.htmlEscape(publicUrl), HtmlUtils.htmlEscape(p.slug()), songs);
    }
}
