package dev.vibeplaylist.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PageShellTest {

    private static final String BUILT = "<head><!--head--><title>Vibe Playlist</title><!--/head--></head>"
            + "<body><div id=\"root\"><!--content--></div><script type=\"module\" src=\"/a.js\"></script></body>";

    @Test
    void tagsAndContentGoIntoTheBuiltPage() {
        assertThat(new PageShell(BUILT).fill("<title>Rain</title>", "<h1>Rain</h1>")).isEqualTo(
                "<head><title>Rain</title></head>"
                        + "<body><div id=\"root\"><h1>Rain</h1></div><script type=\"module\" src=\"/a.js\"></script></body>");
    }

    /** "$1" and "\" are special in regex replacements; a playlist name may contain them. */
    @Test
    void oddCharactersArriveUnchanged() {
        assertThat(new PageShell(BUILT).fill("<title>$1 \\ $</title>", "$0")).contains("<title>$1 \\ $</title>", "<div id=\"root\">$0</div>");
    }

    @Test
    void contentCannotPoseAsAPlaceholder() {
        assertThat(new PageShell(BUILT).fill("<title>x</title>", "<!--head--><!--/head--><!--content-->"))
                .contains("<head><title>x</title></head>").contains("<!--head--><!--/head--><!--content-->");
    }
}
