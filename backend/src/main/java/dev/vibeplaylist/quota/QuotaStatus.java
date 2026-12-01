package dev.vibeplaylist.quota;

import java.time.Instant;

/** Body of GET /api/me/quota, e.g. {"limit":5,"used":2,"remaining":3,"resetsAt":"..."}. */
public record QuotaStatus(int limit, int used, int remaining, Instant resetsAt) {}
