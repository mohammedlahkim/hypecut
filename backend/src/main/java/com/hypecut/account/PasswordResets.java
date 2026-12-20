package com.hypecut.account;

import com.hypecut.shared.error.BadRequestException;
import com.hypecut.shared.error.UnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * "Forgot your password?": a link by email, usable once, for one hour.
 * Only a hash of the link's code is stored: someone reading the database cannot use it.
 */
@Service
class PasswordResets {

    static final Duration LIFETIME = Duration.ofHours(1);
    /** Nobody can flood someone's mailbox by asking again and again. */
    static final Duration BETWEEN_EMAILS = Duration.ofMinutes(2);

    private final AccountService accounts;
    private final JdbcTemplate jdbc;
    private final Mailer mailer;
    private final String frontendUrl;
    private final SecureRandom random = new SecureRandom();

    PasswordResets(AccountService accounts, JdbcTemplate jdbc, Mailer mailer,
                   @Value("${hypecut.frontend-url}") String frontendUrl) {
        this.accounts = accounts;
        this.jdbc = jdbc;
        this.mailer = mailer;
        this.frontendUrl = frontendUrl;
    }

    /** Says nothing about whether the account exists. */
    @Transactional
    void request(String email) {
        if (!mailer.configured()) {
            throw new UnavailableException("Emails are not set up on this server yet, so the password cannot be reset here.");
        }
        UUID userId = accounts.idOf(email);
        if (userId == null) {
            return;
        }
        Instant now = Instant.now();
        Integer recent = jdbc.queryForObject("SELECT count(*) FROM password_resets WHERE user_id = ? AND expires_at > ?",
                Integer.class, userId, Timestamp.from(now.plus(LIFETIME).minus(BETWEEN_EMAILS)));
        if (recent != null && recent > 0) {
            return;
        }
        jdbc.update("DELETE FROM password_resets WHERE user_id = ? OR expires_at < ?", userId, Timestamp.from(now));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.update("INSERT INTO password_resets (token_hash, user_id, expires_at) VALUES (?, ?, ?)",
                hash(code), userId, Timestamp.from(now.plus(LIFETIME)));
        mailer.send(UserAccount.normalize(email), "Choose a new HYPECLUTCH password", """
                Someone asked to change the password of your HYPECLUTCH account.

                Choose a new one here (the link works once, for one hour):
                %s/reset-password#%s

                If it was not you, ignore this email: your password stays the same.
                """.formatted(frontendUrl, code)); // after "#": the code never reaches server logs
    }

    @Transactional
    void reset(String code, String newPassword) {
        List<UUID> users = jdbc.query("DELETE FROM password_resets WHERE token_hash = ? AND expires_at > ? RETURNING user_id",
                (row, i) -> row.getObject(1, UUID.class), hash(code), Timestamp.from(Instant.now()));
        if (users.isEmpty()) {
            throw new BadRequestException("This link was already used or is too old. Ask for a new one.");
        }
        accounts.changePassword(users.getFirst(), newPassword);
    }

    private static String hash(String code) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Sends emails in the background, so the answer takes the same time whether the account exists or not. */
    @Component
    static class Mailer {

        private static final Logger log = LoggerFactory.getLogger(Mailer.class);

        private final ObjectProvider<JavaMailSender> sender;
        private final String host;
        private final String from;

        Mailer(ObjectProvider<JavaMailSender> sender, @Value("${spring.mail.host:}") String host,
               @Value("${hypecut.mail.from:}") String from) {
            this.sender = sender;
            this.host = host;
            this.from = from;
        }

        boolean configured() {
            return !host.isBlank() && !from.isBlank() && sender.getIfAvailable() != null;
        }

        void send(String to, String subject, String text) {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            Thread.startVirtualThread(() -> {
                try {
                    sender.getObject().send(message);
                } catch (MailException e) {
                    log.error("An email could not be sent: {}", e.getMessage());
                }
            });
        }
    }
}
