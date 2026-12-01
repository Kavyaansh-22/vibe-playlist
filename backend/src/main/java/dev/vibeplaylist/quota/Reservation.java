package dev.vibeplaylist.quota;

import java.time.LocalDate;

/** One quota slot taken for a guest on a given day; release it if the work it paid for didn't happen. */
public record Reservation(String guestId, LocalDate day) {}
