package dev.vibeplaylist.llm;

/** The LLM call failed or returned something we can't use. */
public class LlmException extends RuntimeException {

    private final boolean retryable;

    public LlmException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public LlmException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    /** True when trying again might work (overload, timeout, bad output); false when it would fail the same way. */
    public boolean isRetryable() {
        return retryable;
    }
}
