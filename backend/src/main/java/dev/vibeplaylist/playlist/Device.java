package dev.vibeplaylist.playlist;

/** Whether a playlist was made on a phone or a computer, for the site-wide numbers. */
public enum Device {
    MOBILE, DESKTOP, UNKNOWN;

    /**
     * Chrome's Sec-CH-UA-Mobile hint ("?1" or "?0") when it sends one, since Chrome trims its user agent;
     * otherwise the user agent, where every phone browser says "Mobi". Tablets mostly count as desktop.
     */
    public static Device of(String mobileHint, String userAgent) {
        if ("?1".equals(mobileHint)) return MOBILE;
        if ("?0".equals(mobileHint)) return DESKTOP;
        if (userAgent == null || userAgent.isBlank()) return UNKNOWN;
        return userAgent.contains("Mobi") ? MOBILE : DESKTOP;
    }
}
