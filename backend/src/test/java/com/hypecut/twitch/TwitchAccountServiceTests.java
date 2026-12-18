package com.hypecut.twitch;

import com.hypecut.shared.error.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TwitchAccountServiceTests {

    private static final UUID OWNER = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-16T18:00:00Z");
    private static final TwitchProperties PROPERTIES = new TwitchProperties("client", "secret",
            "http://localhost:8080/api/twitch/callback", "http://localhost:4200", "https://id.twitch.tv", "https://api.twitch.tv");

    private TwitchAccountRepository repository;
    private TwitchApiClient api;
    private TwitchAccountService service;

    @BeforeEach
    void setUp() {
        repository = mock(TwitchAccountRepository.class);
        when(repository.findById(any())).thenReturn(Optional.empty());
        api = mock(TwitchApiClient.class);
        when(api.authorizeUrl(any())).thenAnswer(call -> "https://id.twitch.tv/oauth2/authorize?state=" + call.getArgument(0));
        service = new TwitchAccountService(repository, api, PROPERTIES, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void connectsWhenTwitchComesBackWithTheStateWeIssued() {
        String state = stateOf(service.startLogin(OWNER));
        when(api.exchangeCode("the-code")).thenReturn(new TwitchApiClient.Tokens("access", "refresh", 14_000));
        when(api.validate("access")).thenReturn(new TwitchApiClient.Validation("streamer", "42", List.of("clips:edit")));

        UUID connected = service.finishLogin("the-code", state);

        assertThat(connected).isEqualTo(OWNER); // the account that clicked "Connect Twitch", whoever comes back
        verify(repository).save(argThat(account -> account.getOwnerId().equals(OWNER)));
    }

    @Test
    void refusesAnUnknownOrReusedState() {
        assertThatThrownBy(() -> service.finishLogin("code", "forged-state")).isInstanceOf(BadRequestException.class);

        String state = stateOf(service.startLogin(OWNER));
        when(api.exchangeCode("code")).thenReturn(new TwitchApiClient.Tokens("access", "refresh", 14_000));
        when(api.validate("access")).thenReturn(new TwitchApiClient.Validation("streamer", "42", List.of("clips:edit")));
        service.finishLogin("code", state);

        assertThatThrownBy(() -> service.finishLogin("code", state)).isInstanceOf(BadRequestException.class); // usable once
    }

    @Test
    void refusesATokenWithoutTheClipPermission() {
        String state = stateOf(service.startLogin(OWNER));
        when(api.exchangeCode("code")).thenReturn(new TwitchApiClient.Tokens("access", "refresh", 14_000));
        when(api.validate("access")).thenReturn(new TwitchApiClient.Validation("streamer", "42", List.of()));

        assertThatThrownBy(() -> service.finishLogin("code", state)).hasMessageContaining("permission");
        verify(repository, never()).save(any());
    }

    @Test
    void refreshesTheTokenOnlyWhenItIsAboutToExpire() {
        TwitchAccount account = new TwitchAccount(OWNER, "42", "streamer");
        account.updateTokens("still-valid", "refresh", NOW.plusSeconds(3600));
        when(repository.findById(OWNER)).thenReturn(Optional.of(account));

        assertThat(service.accessToken(OWNER, false)).isEqualTo("still-valid");

        account.updateTokens("old", "refresh", NOW.plusSeconds(30)); // expires in 30 s
        when(api.refresh("refresh")).thenReturn(new TwitchApiClient.Tokens("fresh", "refresh-2", 14_000));

        assertThat(service.accessToken(OWNER, false)).isEqualTo("fresh");
        assertThat(account.getRefreshToken()).isEqualTo("refresh-2");
    }

    @Test
    void cannotStartWithoutTwitchAppCredentials() {
        TwitchProperties empty = new TwitchProperties("", "", "x", "x", "x", "x");
        TwitchAccountService unconfigured = new TwitchAccountService(repository, api, empty, Clock.systemUTC());

        assertThatThrownBy(() -> unconfigured.startLogin(OWNER)).hasMessageContaining("TWITCH_CLIENT_ID");
        assertThat(unconfigured.status(OWNER).configured()).isFalse();
    }

    private static String stateOf(String url) {
        return UriComponentsBuilder.fromUriString(url).build().getQueryParams().getFirst("state");
    }
}
