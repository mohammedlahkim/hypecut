package com.hypecut.clip;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClipRepository extends JpaRepository<Clip, UUID> {

    List<Clip> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    List<Clip> findByHighlightIdInOrderByCreatedAtDesc(Collection<UUID> highlightIds);

    List<Clip> findByCreatedAtBefore(Instant moment);

    /** The most recent clip of a highlight, to avoid cutting the same moment twice. */
    Optional<Clip> findFirstByHighlightIdOrderByCreatedAtDesc(UUID highlightId);
}
