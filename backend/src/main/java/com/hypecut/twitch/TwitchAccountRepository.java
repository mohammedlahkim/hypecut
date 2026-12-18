package com.hypecut.twitch;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Keyed by the HYPECLUTCH account id: one Twitch connection per account. */
interface TwitchAccountRepository extends JpaRepository<TwitchAccount, UUID> {
}
