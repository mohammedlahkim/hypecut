package com.hypecut.publish;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface PublicationRepository extends JpaRepository<Publication, UUID> {

    List<Publication> findByClipIdOrderByCreatedAtDesc(UUID clipId);

    boolean existsByClipIdAndPlatformAndStatusIn(UUID clipId, PublishPlatform platform, Collection<Publication.Status> statuses);

    List<Publication> findByStatusIn(Collection<Publication.Status> statuses);
}
