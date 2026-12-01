package dev.vibeplaylist.playlist;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data writes the SQL for these from the method names. */
public interface PlaylistRepository extends JpaRepository<Playlist, Long> {

    Optional<Playlist> findBySlug(String slug);

    boolean existsBySlug(String slug);
}
