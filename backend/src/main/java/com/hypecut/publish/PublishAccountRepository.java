package com.hypecut.publish;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface PublishAccountRepository extends JpaRepository<PublishAccount, UUID> {

    Optional<PublishAccount> findByOwnerIdAndPlatform(UUID ownerId, PublishPlatform platform);

    List<PublishAccount> findByOwnerId(UUID ownerId);
}
