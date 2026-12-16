package com.hypecut.chat.kick;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/**
 * POST /api/webhooks/kick: Kick calls this URL for every event we subscribed to.
 * The body is read as a raw String on purpose: the signature is computed on the exact bytes Kick sent.
 */
@RestController
public class KickWebhookController {

    private static final Logger log = LoggerFactory.getLogger(KickWebhookController.class);

    private final KickApiClient api;
    private final KickChatSource chatSource;
    private final JsonMapper json;

    public KickWebhookController(KickApiClient api, KickChatSource chatSource, JsonMapper json) {
        this.api = api;
        this.chatSource = chatSource;
        this.json = json;
    }

    @PostMapping("/api/webhooks/kick")
    public ResponseEntity<Void> receive(
            @RequestHeader(name = "Kick-Event-Message-Id", required = false) String messageId,
            @RequestHeader(name = "Kick-Event-Message-Timestamp", required = false) String timestamp,
            @RequestHeader(name = "Kick-Event-Signature", required = false) String signature,
            @RequestHeader(name = "Kick-Event-Type", required = false) String eventType,
            @RequestBody String rawBody) {

        if (!KickSignatureVerifier.isValid(api.publicKey(), messageId, timestamp, rawBody, signature)) {
            log.warn("Rejected a Kick webhook with an invalid signature");
            return ResponseEntity.status(401).build(); // not from Kick: ignore it
        }
        if ("chat.message.sent".equals(eventType)) {
            chatSource.dispatch(json.readValue(rawBody, KickChatEvent.class));
        }
        return ResponseEntity.ok().build(); // answer fast: Kick disables webhooks that keep failing
    }
}
