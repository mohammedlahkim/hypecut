package com.hypecut.vertical;

import com.hypecut.clip.ClipStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface VerticalClipRepository extends JpaRepository<VerticalClip, UUID> {

    List<VerticalClip> findByStatusIn(Collection<ClipStatus> statuses);
}
