package dev.vibeplaylist.guest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.http.Cookie;

class GuestIdFilterTest {

    private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    private final GuestIdFilter filter = new GuestIdFilter(false);

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    private void run(Cookie... cookies) throws Exception {
        request = new MockHttpServletRequest("GET", "/api/me/quota");
        if (cookies.length > 0) request.setCookies(cookies);
        response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
    }

    @Test
    void newVisitorGetsAGuestIdCookie() throws Exception {
        run();

        String id = (String) request.getAttribute(GuestIdFilter.ATTRIBUTE);
        assertThat(id).matches(UUID_PATTERN);
        String setCookie = response.getHeader("Set-Cookie");
        assertThat(setCookie)
                .startsWith("vp_guest=" + id)
                .contains("HttpOnly")          // JavaScript can't read it, so injected scripts can't steal it
                .contains("SameSite=Lax")
                .contains("Path=/")
                .contains("Max-Age=31536000"); // one year
    }

    @Test
    void returningVisitorKeepsTheirId() throws Exception {
        String existing = "3f2b8c1e-9a4d-4e7b-8c2a-1d5e6f7a8b9c";

        run(new Cookie("vp_guest", existing));

        assertThat(request.getAttribute(GuestIdFilter.ATTRIBUTE)).isEqualTo(existing);
        assertThat(response.getHeader("Set-Cookie")).as("no new cookie needed").isNull();
    }

    @Test
    void tamperedCookieIsReplaced() throws Exception {
        run(new Cookie("vp_guest", "'; DROP TABLE playlist; --"));

        String id = (String) request.getAttribute(GuestIdFilter.ATTRIBUTE);
        assertThat(id).matches(UUID_PATTERN);
        assertThat(response.getHeader("Set-Cookie")).startsWith("vp_guest=" + id);
    }

    @Test
    void secureFlagIsSetWhenConfigured() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/");
        MockHttpServletResponse res = new MockHttpServletResponse();

        new GuestIdFilter(true).doFilter(req, res, new MockFilterChain());

        assertThat(res.getHeader("Set-Cookie")).contains("Secure");
    }
}
