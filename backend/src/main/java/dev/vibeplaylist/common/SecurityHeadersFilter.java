package dev.vibeplaylist.common;

import java.io.IOException;

import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Tells the browser what our pages never do, so it can refuse if an attacker makes them try. */
public class SecurityHeadersFilter extends OncePerRequestFilter {

    /** Everything comes from our own server, and no other site may show our pages in a frame. The animations set inline styles. */
    private static final String POLICY = "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; "
            + "object-src 'none'; base-uri 'none'; frame-ancestors 'none'";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("Content-Security-Policy", POLICY);
        response.setHeader("X-Content-Type-Options", "nosniff"); // don't guess a file's type from its content
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin"); // other sites see our domain, not which playlist
        chain.doFilter(request, response);
    }
}
