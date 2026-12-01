package dev.vibeplaylist.quota;

import java.time.Instant;

public class QuotaExceededException extends RuntimeException {

    private final Instant resetsAt;

    public QuotaExceededException(Instant resetsAt) {
        super("Daily quota used up");
        this.resetsAt = resetsAt;
    }

    public Instant getResetsAt() {
        return resetsAt;
    }
}
