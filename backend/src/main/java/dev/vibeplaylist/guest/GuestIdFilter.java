package dev.vibeplaylist.guest;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Gives every visitor an anonymous ID (a random UUID in a cookie) so quotas and
 * "my playlists" work without login. Runs before every request; controllers read the
 * ID with {@code @RequestAttribute(GuestIdFilter.ATTRIBUTE)}.
 *
 * <p>Limit: clearing cookies gives a fresh ID and a fresh quota. The per-IP rate limiter
 * caps how fast that can be abused; Spotify login adds accounts, but quotas stay per browser.
 */
public class GuestIdFilter extends OncePerRequestFilter {

    public static final String ATTRIBUTE = "guestId";
    static final String COOKIE = "vp_guest";

    private static final Pattern UUID_FORMAT =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private final boolean secureCookie;

    /** @param secureCookie send the cookie over HTTPS only; true in production, false for http://localhost */
    public GuestIdFilter(boolean secureCookie) {
        this.secureCookie = secureCookie;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String guestId = existingId(request);
        if (guestId == null) {
            guestId = UUID.randomUUID().toString();
            ResponseCookie cookie = ResponseCookie.from(COOKIE, guestId)
                    .httpOnly(true)      // not readable from JavaScript
                    .secure(secureCookie)
                    .sameSite("Lax")     // not sent on cross-site POSTs, which blocks basic CSRF
                    .path("/")
                    .maxAge(Duration.ofDays(365))
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        }
        request.setAttribute(ATTRIBUTE, guestId);
        chain.doFilter(request, response);
    }

    /** The cookie's value if it looks like one we issued; anything else is ignored and replaced. */
    private static String existingId(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie c : request.getCookies()) {
            if (COOKIE.equals(c.getName()) && UUID_FORMAT.matcher(c.getValue()).matches()) {
                return c.getValue();
            }
        }
        return null;
    }
}
