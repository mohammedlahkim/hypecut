package com.hypecut.vertical;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface StreamLayoutRepository extends JpaRepository<StreamLayout, UUID> {
}
