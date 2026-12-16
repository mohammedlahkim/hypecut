package com.hypecut.twitch;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

interface TwitchAccountRepository extends JpaRepository<TwitchAccount, Short> {

    default Optional<TwitchAccount> current() {
        return findById(TwitchAccount.SINGLE_ID);
    }
}
