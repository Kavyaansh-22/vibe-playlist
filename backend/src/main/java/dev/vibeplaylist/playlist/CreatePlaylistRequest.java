package dev.vibeplaylist.playlist;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request body for POST /api/playlists. @Valid in the controller enforces these rules. */
public record CreatePlaylistRequest(
        @NotBlank(message = "Tell us your mood")
        @Size(max = 200, message = "Keep your mood under 200 characters")
        String mood,

        Set<@NotNull(message = "Pick HINDI or ENGLISH") SongLanguage> languages) {

    /** Runs before the fields are set: a missing or null list means "any language". */
    public CreatePlaylistRequest {
        languages = languages == null ? Set.of() : languages;
    }
}
