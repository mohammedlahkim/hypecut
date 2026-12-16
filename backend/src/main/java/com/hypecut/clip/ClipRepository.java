package com.hypecut.clip;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ClipRepository extends JpaRepository<Clip, UUID> {

    List<Clip> findAllByOrderByCreatedAtDesc();
}
