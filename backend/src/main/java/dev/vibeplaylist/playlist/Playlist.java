package dev.vibeplaylist.playlist;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;

/** JPA entity: one object = one row in the playlist table. */
@Entity
public class Playlist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private String slug;

    @Column(nullable = false, updatable = false)
    private String mood;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String description;

    @Enumerated(EnumType.STRING) // stored as 'LLM' / 'FALLBACK', not 0 / 1, so reordering the enum can't corrupt data
    @Column(nullable = false, updatable = false)
    private PlaylistSource source;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private Device device;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** The browser that made it; null for playlists from before owners were recorded. Never shown to others. */
    @Column(updatable = false)
    private String guestId;

    // Stored in playlist_track; "position" keeps the song order.
    @ElementCollection
    @CollectionTable(name = "playlist_track", joinColumns = @JoinColumn(name = "playlist_id"))
    @OrderColumn(name = "position")
    private List<Track> tracks = new ArrayList<>();

    protected Playlist() {} // JPA needs a no-arg constructor to build objects from rows

    public Playlist(String slug, String mood, String name, String description, List<Track> tracks, PlaylistSource source,
                    String guestId, Device device) {
        this.slug = slug;
        this.source = source;
        this.guestId = guestId;
        this.device = device;
        this.mood = mood;
        this.name = name;
        this.description = description;
        this.tracks = new ArrayList<>(tracks);
        this.createdAt = Instant.now();
    }

    public String getSlug() { return slug; }
    public String getMood() { return mood; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public PlaylistSource getSource() { return source; }
    public Instant getCreatedAt() { return createdAt; }
    public List<Track> getTracks() { return tracks; }

    public Device getDevice() { return device; }
}
