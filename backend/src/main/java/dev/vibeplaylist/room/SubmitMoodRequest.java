package dev.vibeplaylist.room;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitMoodRequest(
        @NotBlank(message = "Tell the room your name")
        @Size(max = 20, message = "Keep your name under 20 characters")
        String name,

        @NotBlank(message = "Tell us your mood")
        @Size(max = 200, message = "Keep your mood under 200 characters")
        String mood) {

    /** Runs before validation. One line each, so nobody can fake extra people in the blended prompt. */
    public SubmitMoodRequest {
        name = oneLine(name);
        mood = oneLine(mood);
    }

    private static String oneLine(String text) {
        return text == null ? null : text.replaceAll("[\\s\\v\\p{Cntrl}\\u0085]+", " ").strip();
    }
}
