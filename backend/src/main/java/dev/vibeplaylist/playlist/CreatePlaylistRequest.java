package dev.vibeplaylist.playlist;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request body for POST /api/playlists. @Valid in the controller enforces these rules. */
public record CreatePlaylistRequest(
        @NotBlank(message = "Tell us your mood")
        @Size(max = 200, message = "Keep your mood under 200 characters")
        String mood) {}
