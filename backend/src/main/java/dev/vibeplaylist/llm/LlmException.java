package dev.vibeplaylist.llm;

/** The LLM call failed or returned something we can't use. */
public class LlmException extends RuntimeException {

    public LlmException(String message) {
        super(message);
    }

    public LlmException(String message, Throwable cause) {
        super(message, cause);
    }
}
