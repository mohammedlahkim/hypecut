package com.hypecut.account;

import com.hypecut.shared.error.ConflictException;
import com.hypecut.shared.error.NotFoundException;
import com.hypecut.shared.error.PaymentRequiredException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Accounts: creating them, finding them for login, free tries and the subscription state. */
@Service
@Transactional(readOnly = true)
public class AccountService implements UserDetailsService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    @Autowired
    public AccountService(UserAccountRepository repository, PasswordEncoder passwordEncoder, JdbcTemplate jdbc) {
        this(repository, passwordEncoder, jdbc, Clock.systemUTC());
    }

    AccountService(UserAccountRepository repository, PasswordEncoder passwordEncoder, JdbcTemplate jdbc, Clock clock) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public AccountPrincipal signup(String email, String password) {
        String normalized = UserAccount.normalize(email);
        if (repository.existsByEmail(normalized)) {
            throw new ConflictException("An account already exists for this email");
        }
        UserAccount saved;
        try {
            saved = repository.saveAndFlush(new UserAccount(normalized, passwordEncoder.encode(password)));
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("An account already exists for this email", e);
        }
        if (repository.count() == 1) {
            adoptOrphans(saved.getId());
        }
        return AccountPrincipal.of(saved);
    }

    /**
     * Streams and clips from before accounts existed belong to nobody: the very first account (the owner of
     * this HYPECLUTCH install) takes them, so nothing made before the update disappears.
     */
    private void adoptOrphans(UUID ownerId) {
        int streams = jdbc.update("UPDATE streams SET owner_id = ? WHERE owner_id IS NULL", ownerId);
        int clips = jdbc.update("UPDATE clips SET owner_id = ? WHERE owner_id IS NULL", ownerId);
        if (streams + clips > 0) {
            log.info("First account adopted {} existing streams and {} clips", streams, clips);
        }
    }

    /** Used by Spring Security at login. */
    @Override
    public AccountPrincipal loadUserByUsername(String email) {
        return repository.findByEmail(UserAccount.normalize(email))
                .map(AccountPrincipal::of)
                .orElseThrow(() -> new UsernameNotFoundException("No account for this email"));
    }

    public MeResponse me(UUID id) {
        return MeResponse.from(find(id), clock.instant());
    }

    public boolean isPro(UUID id) {
        return find(id).isPro(clock.instant());
    }

    /**
     * Called before something that costs a try (watching a new stream's chat): free with a plan,
     * otherwise one of the {@value UserAccount#FREE_TRIES} free tries, otherwise 402.
     */
    @Transactional
    public void useTry(UUID id) {
        UserAccount account = find(id);
        if (account.isPro(clock.instant())) return;
        if (!account.useFreeTry()) {
            throw new PaymentRequiredException(
                    "Your %d free tries are used. Pick a plan to keep watching chats.".formatted(UserAccount.FREE_TRIES));
        }
    }

    /** The payment provider told us about a subscription of this account. */
    @Transactional
    public void applySubscription(UUID id, Plan plan, String subscriptionId, String status,
                                  Instant renewsAt, Instant endsAt, String manageUrl) {
        find(id).applySubscription(plan, subscriptionId, status, renewsAt, endsAt, manageUrl);
    }

    private UserAccount find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Account not found"));
    }

    Instant now() {
        return clock.instant();
    }
}
