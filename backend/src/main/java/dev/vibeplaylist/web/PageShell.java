package dev.vibeplaylist.web;

/** The built index.html, with gaps the server can fill before the app's JavaScript takes over. */
public record PageShell(String html) {

    private static final String HEAD = "<!--head-->";
    private static final String HEAD_END = "<!--/head-->";
    private static final String CONTENT = "<!--content-->";

    /** Works by position in the original, so nothing inside head or content can pose as a gap. */
    public String fill(String head, String content) {
        int headStart = html.indexOf(HEAD);
        int headEnd = html.indexOf(HEAD_END) + HEAD_END.length();
        int gap = html.indexOf(CONTENT);
        if (headStart < 0 || headEnd <= headStart || gap < headEnd) {
            throw new IllegalStateException("index.html has lost its head or content markers");
        }
        return html.substring(0, headStart) + head + html.substring(headEnd, gap) + content
                + html.substring(gap + CONTENT.length());
    }
}
