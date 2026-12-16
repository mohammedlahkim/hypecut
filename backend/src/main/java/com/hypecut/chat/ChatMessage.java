package com.hypecut.chat;

import java.time.Instant;

/** One message written in a Twitch chat. A record = a simple data holder (fields + constructor + getters, generated). */
public record ChatMessage(String channel, String user, String text, Instant receivedAt) {
}
