package dev.vibeplaylist.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.vibeplaylist.llm.LlmException;

/** Catches exceptions thrown by any controller and turns them into problem+json responses. */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** 502 Bad Gateway: our upstream (the LLM) failed, not the client. Details go to logs, not users. */
    @ExceptionHandler(LlmException.class)
    public ProblemDetail llmFailed(LlmException e) {
        log.warn("Playlist generation failed: {}", e.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
                "We couldn't make your playlist right now. Please try again in a moment.");
        problem.setTitle("Playlist generation failed");
        return problem;
    }
}
