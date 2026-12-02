package dev.vibeplaylist.ratelimit;

import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Runs before every /api, /p and /auth controller method (a Spring MVC "interceptor"). Per-IP limits:
 * a generous one for all requests, a tight one for generating playlists, which costs an LLM
 * call, and exporting them, which costs up to 17 Spotify calls, and a higher one of their own for room polls. Throwing here skips the controller;
 * ApiExceptionHandler turns it into a 429.
 */
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiter allRequests;
    private final RateLimiter generation;
    private final RateLimiter roomPolls;

    public RateLimitInterceptor(RateLimiter allRequests, RateLimiter generation, RateLimiter roomPolls) {
        this.allRequests = allRequests;
        this.generation = generation;
        this.roomPolls = roomPolls;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // Behind a proxy this is the proxy's IP unless SERVER_FORWARD_HEADERS_STRATEGY=native is set (see README).
        // Off by default: without a proxy, anyone could send a fake X-Forwarded-For and dodge the limits.
        String ip = request.getRemoteAddr();

        // The route Spring matched, not the raw URL: /api/%70laylists reaches the same controller.
        String route = request.getMethod() + " " + request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (route.equals("GET /api/rooms/{code}")) {
            check(roomPolls.tryAcquire(ip));
            return true;
        }
        check(allRequests.tryAcquire(ip));
        if (route.equals("POST /api/playlists") || route.equals("POST /api/rooms/{code}/generate")
                || route.equals("POST /api/playlists/{slug}/export/spotify")) {
            check(generation.tryAcquire(ip));
        }
        return true;
    }

    private static void check(RateLimitDecision decision) {
        if (!decision.allowed()) {
            throw new RateLimitExceededException(decision.retryAfter());
        }
    }
}
