package dev.vibeplaylist.llm;

import java.util.List;

import dev.vibeplaylist.playlist.Track;

/** A checked, cleaned playlist straight from the LLM, before it is saved. */
public record GeneratedPlaylist(String name, String description, List<Track> tracks) {}
