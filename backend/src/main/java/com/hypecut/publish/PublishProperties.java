package com.hypecut.publish;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The developer apps used to post videos. Empty keys = that platform is not offered.
 *
 * @param publicUrl   address of this backend seen from the browser: the platforms send the user back to
 *                    publicUrl + /api/publish/{platform}/callback, which must be registered in their console
 * @param frontendUrl where the browser goes after connecting
 */
@ConfigurationProperties("hypecut.publish")
public record PublishProperties(
        @DefaultValue("http://localhost:8080") String publicUrl,
        @DefaultValue("http://localhost:4200") String frontendUrl,
        @DefaultValue Keys youtube,
        @DefaultValue Keys tiktok
) {

    public record Keys(@DefaultValue("") String clientId, @DefaultValue("") String clientSecret) {

        boolean present() {
            return !clientId.isBlank() && !clientSecret.isBlank();
        }

        /** Never print the secret. */
        @Override
        public String toString() {
            return "Keys[present=%s]".formatted(present());
        }
    }

    String redirectUri(PublishPlatform platform) {
        return publicUrl + "/api/publish/" + platform.name().toLowerCase(java.util.Locale.ROOT) + "/callback";
    }
}
