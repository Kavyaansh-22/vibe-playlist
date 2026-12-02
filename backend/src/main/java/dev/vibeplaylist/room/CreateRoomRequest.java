package dev.vibeplaylist.room;

import java.util.Set;

import dev.vibeplaylist.playlist.SongLanguage;
import jakarta.validation.constraints.NotNull;

public record CreateRoomRequest(Set<@NotNull(message = "Pick HINDI or ENGLISH") SongLanguage> languages) {

    public CreateRoomRequest {
        languages = languages == null ? Set.of() : languages;
    }
}
