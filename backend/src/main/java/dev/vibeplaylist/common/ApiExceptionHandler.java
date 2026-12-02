package dev.vibeplaylist.common;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import dev.vibeplaylist.quota.QuotaExceededException;
import dev.vibeplaylist.ratelimit.RateLimitExceededException;
import dev.vibeplaylist.spotify.SpotifyException;

/**
 * One error format for the whole API: RFC 9457 problem+json
 * ({"type","title","status","detail", ...extras}).
 * Extending ResponseEntityExceptionHandler keeps Spring's built-in handling for
 * 400 malformed JSON, 405, 415 etc.; we only add what it lacks.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final Clock clock;

    public ApiExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    /** 400 for @Valid failures, listing each bad field so the frontend can show it next to the input. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, String>> errors = e.getBindingResult().getFieldErrors().stream()
                .map(f -> Map.of("field", f.getField(), "message", String.valueOf(f.getDefaultMessage())))
                .toList();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                errors.isEmpty() ? "Invalid request" : errors.getFirst().get("message"));
        problem.setTitle("Invalid request");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(e, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    /** 429 for short bursts. Retry-After (seconds) tells clients exactly when to try again. */
    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ProblemDetail> rateLimited(RateLimitExceededException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "You're going a bit fast. Take a breath and try again in a moment.");
        problem.setTitle("Too many requests");
        return tooManyRequests(problem, e.getRetryAfter());
    }

    /** 429 for the daily quota, with when it resets. */
    @ExceptionHandler(QuotaExceededException.class)
    public ResponseEntity<ProblemDetail> quotaExceeded(QuotaExceededException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "You've made all your playlists for today. New ones unlock at midnight.");
        problem.setTitle("Daily limit reached");
        problem.setProperty("resetsAt", e.getResetsAt());
        return tooManyRequests(problem, Duration.between(clock.instant(), e.getResetsAt()));
    }

    @ExceptionHandler(SpotifyException.class)
    public ResponseEntity<ProblemDetail> spotify(SpotifyException e) {
        return switch (e.getReason()) {
            case LOGIN_NEEDED -> spotify(HttpStatus.UNAUTHORIZED, "Spotify login needed", "Connect Spotify to export this playlist.");
            case LIMITED_BETA -> spotify(HttpStatus.FORBIDDEN, "Limited beta", "Spotify export is in limited beta.");
            case NO_SONGS -> spotify(HttpStatus.CONFLICT, "No songs found", "Spotify has none of these songs.");
            case UNAVAILABLE -> spotify(HttpStatus.BAD_GATEWAY, "Spotify unavailable", "Spotify didn't answer properly. Try again in a bit.");
            case RATE_LIMITED -> {
                ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                        "Spotify is busy. Try again in a moment.");
                problem.setTitle("Too many requests");
                yield tooManyRequests(problem, e.getRetryAfter());
            }
        };
    }

    private static ResponseEntity<ProblemDetail> spotify(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return ResponseEntity.status(status).body(problem);
    }

    private static ResponseEntity<ProblemDetail> tooManyRequests(ProblemDetail problem, Duration wait) {
        // Round up so clients never retry a moment too early; always at least 1 second.
        long seconds = Math.max(1, (wait.toMillis() + 999) / 1000);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds))
                .body(problem);
    }

    /** Anything we didn't plan for: log the full stack trace, tell the client nothing internal. */
    @ExceptionHandler(Exception.class)
    public ProblemDetail unexpected(Exception e) {
        log.error("Unhandled error", e);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Something went wrong on our side. Please try again.");
        problem.setTitle("Internal error");
        return problem;
    }
}
