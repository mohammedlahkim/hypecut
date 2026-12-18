package com.hypecut.account;

import com.hypecut.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/** One account never sees, changes or deletes another account's streams, highlights and clips. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OwnershipIntegrationTests {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private AccountService accounts;

    private AccountPrincipal alice;
    private AccountPrincipal bob;

    @BeforeEach
    void twoAccounts() {
        alice = accounts.signup("alice-" + UUID.randomUUID() + "@example.com", "alice password");
        bob = accounts.signup("bob-" + UUID.randomUUID() + "@example.com", "bob password!");
    }

    @Test
    void anotherAccountsStreamIsInvisible() {
        String location = create(alice, "shared_channel").getResponse().getHeader("Location");

        assertThat(mvc.get().uri(location).with(user(alice))).hasStatusOk();
        assertThat(mvc.get().uri(location).with(user(bob))).hasStatus(404);
        assertThat(mvc.get().uri(location + "/highlights").with(user(bob))).hasStatus(404);
        assertThat(mvc.get().uri(location + "/monitoring").with(user(bob))).hasStatus(404);
        assertThat(mvc.get().uri("/api/clips?streamId=" + location.substring(location.lastIndexOf('/') + 1)).with(user(bob)))
                .hasStatus(404);
        assertThat(mvc.put().uri(location + "/obs-auto-clip").with(user(bob)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}")).hasStatus(404);
        assertThat(mvc.delete().uri(location).with(user(bob)).with(csrf())).hasStatus(404);
        assertThat(mvc.get().uri(location).with(user(alice))).hasStatusOk(); // still there
    }

    @Test
    void eachAccountListsOnlyItsOwnStreams() {
        create(alice, "alice_only");

        assertThat(mvc.get().uri("/api/streams?size=100").with(user(alice))).bodyJson()
                .extractingPath("$.content[*].externalId").asArray().contains("alice_only");
        assertThat(mvc.get().uri("/api/streams?size=100").with(user(bob))).bodyJson()
                .extractingPath("$.content[*].externalId").asArray().doesNotContain("alice_only");
    }

    @Test
    void twoAccountsCanFollowTheSameChannel() {
        assertThat(create(alice, "big_channel")).hasStatus(201);
        assertThat(create(bob, "big_channel")).hasStatus(201);
        assertThat(create(bob, "big_channel")).hasStatus(409);
    }

    private MvcTestResult create(AccountPrincipal who, String channel) {
        return mvc.post().uri("/api/streams").with(user(who)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"platform":"TWITCH","sourceType":"LIVE","externalId":"%s"}
                        """.formatted(channel)).exchange();
    }
}
