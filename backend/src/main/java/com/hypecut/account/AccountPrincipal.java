package com.hypecut.account;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * The logged-in account, as Spring Security keeps it in the session.
 * Controllers receive it with {@code @AuthenticationPrincipal AccountPrincipal me} and use {@link #id()}.
 */
public record AccountPrincipal(UUID id, String email, String passwordHash) implements UserDetails, Serializable {

    static AccountPrincipal of(UserAccount account) {
        return new AccountPrincipal(account.getId(), account.getEmail(), account.getPasswordHash());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    /** Never print the hash in logs. */
    @Override
    public String toString() {
        return "AccountPrincipal[id=%s, email=%s]".formatted(id, email);
    }
}
