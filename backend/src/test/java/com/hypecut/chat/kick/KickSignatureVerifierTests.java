package com.hypecut.chat.kick;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/** We play Kick: sign with our own private key, then check the verifier accepts only untouched messages. */
class KickSignatureVerifierTests {

    private static final String ID = "01JHQ0000000000000000000";
    private static final String TIMESTAMP = "2026-12-16T20:00:00Z";
    private static final String BODY = "{\"content\":\"KEKW\"}";

    private static KeyPair kick;
    private static KeyPair attacker;

    @BeforeAll
    static void keys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        kick = generator.generateKeyPair();
        attacker = generator.generateKeyPair();
    }

    @Test
    void acceptsAMessageSignedByKick() throws Exception {
        assertThat(KickSignatureVerifier.isValid(kick.getPublic(), ID, TIMESTAMP, BODY, sign(kick, ID, TIMESTAMP, BODY)))
                .isTrue();
    }

    @Test
    void rejectsAModifiedBody() throws Exception {
        String signature = sign(kick, ID, TIMESTAMP, BODY);

        assertThat(KickSignatureVerifier.isValid(kick.getPublic(), ID, TIMESTAMP, "{\"content\":\"fake\"}", signature))
                .isFalse();
    }

    @Test
    void rejectsAMessageSignedBySomeoneElse() throws Exception {
        assertThat(KickSignatureVerifier.isValid(kick.getPublic(), ID, TIMESTAMP, BODY, sign(attacker, ID, TIMESTAMP, BODY)))
                .isFalse();
    }

    @Test
    void rejectsMissingOrGarbageSignatures() {
        assertThat(KickSignatureVerifier.isValid(kick.getPublic(), ID, TIMESTAMP, BODY, null)).isFalse();
        assertThat(KickSignatureVerifier.isValid(kick.getPublic(), ID, TIMESTAMP, BODY, "not base64 !!")).isFalse();
    }

    private static String sign(KeyPair keys, String id, String timestamp, String body) throws Exception {
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(keys.getPrivate());
        signer.update((id + "." + timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signer.sign());
    }
}
