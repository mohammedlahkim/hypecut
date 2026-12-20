package com.hypecut.publish;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.IOException;
import java.nio.file.Path;

/** One platform: connecting an account (OAuth 2) and sending it a video. No state, no database. */
interface Publisher {

    PublishPlatform platform();

    boolean configured();

    String authorizeUrl(String state);

    Tokens exchangeCode(String code);

    /** The answer may hold a new refresh token: the old one then stops working. */
    Tokens refresh(String refreshToken);

    void revoke(Tokens tokens);

    Sent send(String accessToken, Path video, Post post) throws IOException, InterruptedException;

    record Tokens(@JsonProperty("access_token") String accessToken,
                  @JsonProperty("refresh_token") String refreshToken,
                  @JsonProperty("expires_in") long expiresIn,
                  @JsonProperty("scope") String scope) {

        @Override
        public String toString() {
            return "Tokens[hidden]";
        }
    }

    enum Privacy {
        PRIVATE, UNLISTED, PUBLIC
    }

    record Post(String title, String description, Privacy privacy) {
    }

    /**
     * @param url  where to see the video, null when the platform gives none
     * @param note what is left to do, or what the platform decided
     */
    record Sent(String url, String note) {
    }

    /** A refusal of the platform, said in words the user understands. */
    class RefusedException extends RuntimeException {
        RefusedException(String message) {
            super(message);
        }
    }
}
