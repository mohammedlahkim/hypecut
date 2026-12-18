package com.hypecut.billing;

import tools.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

/** The one Lemon Squeezy call we make: create a checkout page for a plan. Docs: docs.lemonsqueezy.com/api/checkouts */
@Component
class LemonSqueezyClient {

    private static final MediaType JSON_API = MediaType.parseMediaType("application/vnd.api+json");

    private final BillingProperties properties;
    private final RestClient api;

    LemonSqueezyClient(BillingProperties properties) {
        this.properties = properties;
        this.api = RestClient.builder().baseUrl(properties.apiUrl()).build();
    }

    /** @return the URL of the hosted checkout page */
    String createCheckout(String variantId, UUID userId, String email, String redirectUrl) {
        Map<String, Object> body = Map.of("data", Map.of(
                "type", "checkouts",
                "attributes", Map.of(
                        // custom data comes back in every webhook: that is how we know whose subscription it is
                        "checkout_data", Map.of("email", email, "custom", Map.of("user_id", userId.toString())),
                        "product_options", Map.of("redirect_url", redirectUrl)),
                "relationships", Map.of(
                        "store", Map.of("data", Map.of("type", "stores", "id", properties.storeId())),
                        "variant", Map.of("data", Map.of("type", "variants", "id", variantId)))));
        JsonNode response = api.post().uri("/v1/checkouts")
                .header("Authorization", "Bearer " + properties.apiKey())
                .accept(JSON_API)
                .contentType(JSON_API)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        return response.path("data").path("attributes").path("url").asString();
    }
}
