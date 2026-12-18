package com.hypecut.stream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface StreamRepository extends JpaRepository<Stream, UUID> {

    /**
     * Derived query: Spring Data generates the JPQL from the method name.
     * Served by the uk_streams_owner_platform_source_external_id unique index.
     */
    Optional<Stream> findByOwnerIdAndPlatformAndSourceTypeAndExternalId(UUID ownerId, Platform platform,
                                                                         SourceType sourceType, String externalId);

    /** Streams nobody owns (created by the debug runner). */
    Optional<Stream> findByOwnerIdIsNullAndPlatformAndSourceTypeAndExternalId(Platform platform, SourceType sourceType,
                                                                              String externalId);

    Page<Stream> findByOwnerId(UUID ownerId, Pageable pageable);
}
