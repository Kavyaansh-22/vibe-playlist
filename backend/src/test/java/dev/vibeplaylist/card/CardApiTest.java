package dev.vibeplaylist.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import dev.vibeplaylist.TestcontainersConfiguration;
import dev.vibeplaylist.playlist.Device;
import dev.vibeplaylist.playlist.Playlist;
import dev.vibeplaylist.playlist.PlaylistRepository;
import dev.vibeplaylist.playlist.PlaylistSource;
import dev.vibeplaylist.playlist.Track;

@SpringBootTest(properties = {"limits.requests-per-minute=5", "app.public-url=https://vibe.example", "app.secure-cookies=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CardApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PlaylistRepository playlists;

    @MockitoSpyBean
    private CardRenderer renderer;

    private final String ip = "10.9." + (int) (Math.random() * 250) + "." + (int) (Math.random() * 250);

    private String saved(String name, String mood) {
        String slug = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return playlists.save(new Playlist(slug, mood, name, "Rain & chai", List.of(new Track("Tum Se Hi", "Mohit")), PlaylistSource.LLM, null, Device.DESKTOP))
                .getSlug();
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder from(String url) {
        return get(url).with(r -> { r.setRemoteAddr(ip); return r; });
    }

    @Test
    void cardIsAStorySizedPng() throws Exception {
        byte[] png = mvc.perform(from("/api/playlists/" + saved("Monsoon", "rain") + "/card.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(ImageIO.read(new ByteArrayInputStream(png)).getHeight()).isEqualTo(1920);
    }

    @Test
    void previewIsALandscapePng() throws Exception {
        byte[] png = mvc.perform(from("/api/playlists/" + saved("Monsoon", "rain") + "/preview.png"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(ImageIO.read(new ByteArrayInputStream(png)).getWidth()).isEqualTo(1200);
    }

    @Test
    void cardIsDrawnOnceAndBrowsersKeepTheirCopy() throws Exception {
        String url = "/api/playlists/" + saved("Once", "rain") + "/card.png";

        String etag = mvc.perform(from(url))
                .andExpect(header().string("Cache-Control", "max-age=86400, private")) // private: it carries the guest cookie
                .andReturn().getResponse().getHeader("ETag");
        mvc.perform(from(url)).andExpect(status().isOk());
        mvc.perform(from(url).header("If-None-Match", etag)).andExpect(status().isNotModified());

        verify(renderer, times(1)).draw(any(), eq(CardFormat.STORY));
    }

    @Test
    void unknownPlaylistIs404() throws Exception {
        mvc.perform(from("/api/playlists/doesNotX/card.png")).andExpect(status().isNotFound());
        mvc.perform(from("/api/playlists/doesNotX/preview.png")).andExpect(status().isNotFound());
        mvc.perform(from("/p/doesNotX")).andExpect(status().isNotFound());
    }

    @Test
    void sharedLinkCarriesPreviewTags() throws Exception {
        String slug = saved("Monsoon Chai", "rain");

        mvc.perform(from("/p/" + slug))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("<meta property=\"og:title\" content=\"Monsoon Chai\">")))
                .andExpect(content().string(containsString("<meta property=\"og:description\" content=\"Rain &amp; chai\">")))
                .andExpect(content().string(containsString("<meta property=\"og:url\" content=\"https://vibe.example/p/" + slug + "\">")))
                .andExpect(content().string(containsString(
                        "<meta property=\"og:image\" content=\"https://vibe.example/api/playlists/" + slug + "/preview.png\">")))
                .andExpect(content().string(containsString("<meta name=\"twitter:card\" content=\"summary_large_image\">")));
    }

    @Test
    void playlistTextCannotInjectHtml() throws Exception {
        mvc.perform(from("/p/" + saved("\"><script>alert(1)</script>", "x")))
                .andExpect(content().string(not(containsString("<script>"))))
                .andExpect(content().string(containsString("&quot;&gt;&lt;script&gt;")));
    }

    @Test
    void sharedPagesAreRateLimitedToo() throws Exception {
        String slug = saved("Limited", "rain");
        for (int i = 0; i < 5; i++) mvc.perform(from("/p/" + slug)).andExpect(status().isOk());

        mvc.perform(from("/p/" + slug)).andExpect(status().isTooManyRequests());
    }
}
