package dev.vibeplaylist.common;

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.vibeplaylist.guest.GuestIdFilter;
import dev.vibeplaylist.ratelimit.RateLimitInterceptor;
import dev.vibeplaylist.ratelimit.SlidingWindowRateLimiter;

/** Plugs the guest-ID filter and the rate-limit interceptor into Spring MVC. */
@Configuration
@EnableScheduling
public class WebConfig implements WebMvcConfigurer {

    private final SlidingWindowRateLimiter allRequests;
    private final SlidingWindowRateLimiter generation;
    private final SlidingWindowRateLimiter roomPolls;

    public WebConfig(LimitProperties limits, Clock clock) {
        Duration minute = Duration.ofMinutes(1);
        this.allRequests = new SlidingWindowRateLimiter(limits.requestsPerMinute(), minute, clock);
        this.generation = new SlidingWindowRateLimiter(limits.generatePerMinute(), minute, clock);
        this.roomPolls = new SlidingWindowRateLimiter(limits.roomPollsPerMinute(), minute, clock);
    }

    /** A Filter bean is applied to every request automatically. */
    @Bean
    GuestIdFilter guestIdFilter(@Value("${app.secure-cookies}") boolean secureCookies) {
        return new GuestIdFilter(secureCookies);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RateLimitInterceptor(allRequests, generation, roomPolls)).addPathPatterns("/api/**", "/p/**", "/auth/**");
    }

    /** Every 5 minutes, drop IPs with no recent requests so memory stays bounded. */
    @Scheduled(fixedRate = 5, timeUnit = java.util.concurrent.TimeUnit.MINUTES)
    void evictIdleRateLimitKeys() {
        allRequests.evictIdle();
        generation.evictIdle();
        roomPolls.evictIdle();
    }
}
