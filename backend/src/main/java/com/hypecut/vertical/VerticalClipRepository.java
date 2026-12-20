package com.hypecut.vertical;

import com.hypecut.clip.ClipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface VerticalClipRepository extends JpaRepository<VerticalClip, UUID> {

    List<VerticalClip> findByStatusIn(Collection<ClipStatus> statuses);

    @Query("select v.clipId from VerticalClip v, Clip c where c.id = v.clipId and c.ownerId = :ownerId")
    List<UUID> findClipIdsByOwner(UUID ownerId);
}
