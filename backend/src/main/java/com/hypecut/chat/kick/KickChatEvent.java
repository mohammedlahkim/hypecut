package com.hypecut.chat.kick;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Body of Kick's "chat.message.sent" webhook (only the fields we use). */
record KickChatEvent(
        @JsonProperty("message_id") String messageId,
        KickUser broadcaster,
        KickUser sender,
        String content,
        @JsonProperty("created_at") String createdAt
) {

    record KickUser(
            @JsonProperty("user_id") long userId,
            String username,
            @JsonProperty("channel_slug") String channelSlug
    ) {
    }
}
