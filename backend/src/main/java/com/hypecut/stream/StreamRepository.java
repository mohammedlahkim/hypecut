package com.hypecut.stream;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface StreamRepository extends JpaRepository<Stream, UUID> {

    /**
     * Derived query: Spring Data generates the JPQL from the method name.
     * Served by the uk_streams_platform_source_external_id unique index.
     */
    Optional<Stream> findByPlatformAndSourceTypeAndExternalId(Platform platform, SourceType sourceType, String externalId);
}
