package dev.vibeplaylist.ratelimit;

import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Runs before every /api controller method (a Spring MVC "interceptor"). Two per-IP limits:
 * a generous one for all requests, and a tight one for generating playlists, which costs
 * an LLM call. Throwing here skips the controller; ApiExceptionHandler turns it into a 429.
 */
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiter allRequests;
    private final RateLimiter generation;

    public RateLimitInterceptor(RateLimiter allRequests, RateLimiter generation) {
        this.allRequests = allRequests;
        this.generation = generation;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // shortcut: getRemoteAddr is the proxy's IP behind a load balancer; set
        // server.forward-headers-strategy when deploying (Phase 11) so it reads X-Forwarded-For safely.
        String ip = request.getRemoteAddr();

        check(allRequests.tryAcquire(ip));
        if ("POST".equals(request.getMethod()) && "/api/playlists".equals(request.getRequestURI())) {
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
