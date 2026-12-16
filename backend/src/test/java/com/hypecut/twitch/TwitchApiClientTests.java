package com.hypecut.twitch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** The real HTTP requests and JSON parsing, against a fake Twitch server. */
class TwitchApiClientTests {

    private MockRestServiceServer twitch;
    private TwitchApiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        twitch = MockRestServiceServer.bindTo(builder).build();
        client = new TwitchApiClient(new TwitchProperties("my-client", "my-secret",
                "http://localhost:8080/api/twitch/callback", "http://localhost:4200",
                "https://id.twitch.tv", "https://api.twitch.tv"), builder);
    }

    @Test
    void buildsTheAuthorizeUrlWithTheClipScope() {
        assertThat(client.authorizeUrl("abc"))
                .startsWith("https://id.twitch.tv/oauth2/authorize?")
                .contains("client_id=my-client", "scope=clips:edit", "state=abc",
                        "redirect_uri=http://localhost:8080/api/twitch/callback");
    }

    @Test
    void tradesTheCodeForTokens() {
        twitch.expect(requestTo("https://id.twitch.tv/oauth2/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(java.util.Map.of("code", "c0de", "grant_type", "authorization_code")))
                .andRespond(withSuccess("""
                        {"access_token":"at","refresh_token":"rt","expires_in":14000,"scope":["clips:edit"],"token_type":"bearer"}
                        """, MediaType.APPLICATION_JSON));

        TwitchApiClient.Tokens tokens = client.exchangeCode("c0de");

        assertThat(tokens.accessToken()).isEqualTo("at");
        assertThat(tokens.refreshToken()).isEqualTo("rt");
        assertThat(tokens.expiresIn()).isEqualTo(14000);
    }

    @Test
    void findsTheChannelIdThenCreatesAClip() {
        twitch.expect(requestTo("https://api.twitch.tv/helix/users?login=kamet0"))
                .andExpect(header("Authorization", "Bearer at"))
                .andExpect(header("Client-Id", "my-client"))
                .andRespond(withSuccess("""
                        {"data":[{"id":"12345","login":"kamet0"}]}
                        """, MediaType.APPLICATION_JSON));
        twitch.expect(requestTo("https://api.twitch.tv/helix/clips?broadcaster_id=12345"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(org.springframework.http.HttpStatus.ACCEPTED).contentType(MediaType.APPLICATION_JSON).body("""
                        {"data":[{"id":"FunnyClip123","edit_url":"https://clips.twitch.tv/FunnyClip123/edit"}]}
                        """));

        assertThat(client.userId("at", "kamet0")).isEqualTo("12345");
        assertThat(client.createClip("at", "12345")).isEqualTo("FunnyClip123");
        twitch.verify();
    }
}
