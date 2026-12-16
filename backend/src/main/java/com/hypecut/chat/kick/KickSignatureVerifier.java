package com.hypecut.chat.kick;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Base64;

/**
 * Checks that a webhook really comes from Kick.
 * <p>
 * Our webhook URL is public: anyone could POST fake chat messages to it. Kick signs every request with its
 * private RSA key; only Kick has it. We verify with Kick's public key (docs.kick.com, "Webhook security"):
 * signed text = messageId + "." + timestamp + "." + raw body, algorithm RSA PKCS#1 v1.5 with SHA-256.
 */
public final class KickSignatureVerifier {

    private KickSignatureVerifier() {
    }

    public static boolean isValid(PublicKey kickKey, String messageId, String timestamp, String rawBody, String signatureBase64) {
        if (messageId == null || timestamp == null || rawBody == null || signatureBase64 == null) {
            return false;
        }
        try {
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(kickKey);
            verifier.update((messageId + "." + timestamp + "." + rawBody).getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(signatureBase64));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false; // malformed signature = not from Kick
        }
    }
}
