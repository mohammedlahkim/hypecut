package com.hypecut.chat.kick;

import com.hypecut.chat.ChatMessage;
import com.hypecut.chat.ChatSource.ChatSubscription;
import com.hypecut.chat.kick.KickChatEvent.KickUser;
import com.hypecut.shared.error.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KickChatSourceTests {

    private final KickApiClient api = mock(KickApiClient.class);
    private final KickChatSource source = new KickChatSource(api);
    private final List<ChatMessage> received = new ArrayList<>();

    @Test
    void messagesOfASubscribedChannelReachTheListener() {
        when(api.broadcasterUserId("xqc")).thenReturn(676L);
        when(api.subscribeToChat(676L)).thenReturn("sub-1");

        source.subscribe("xqc", received::add);
        source.dispatch(event(676, "alice", "KEKW"));

        assertThat(received).singleElement()
                .satisfies(m -> {
                    assertThat(m.channel()).isEqualTo("xqc");
                    assertThat(m.user()).isEqualTo("alice");
                    assertThat(m.text()).isEqualTo("KEKW");
                });
    }

    @Test
    void messagesOfOtherChannelsAreIgnored() {
        when(api.broadcasterUserId("xqc")).thenReturn(676L);
        when(api.subscribeToChat(676L)).thenReturn("sub-1");
        source.subscribe("xqc", received::add);

        source.dispatch(event(999, "bob", "hi"));

        assertThat(received).isEmpty();
    }

    @Test
    void closingUnsubscribesFromKickAndStopsDelivery() {
        when(api.broadcasterUserId("xqc")).thenReturn(676L);
        when(api.subscribeToChat(676L)).thenReturn("sub-1");
        ChatSubscription subscription = source.subscribe("xqc", received::add);

        subscription.close();
        source.dispatch(event(676, "alice", "late"));

        verify(api).unsubscribe("sub-1");
        assertThat(received).isEmpty();
    }

    @Test
    void kicksRefusalIsShownAsA400WithKicksReason() {
        when(api.broadcasterUserId("xqc")).thenReturn(676L);
        when(api.subscribeToChat(676L)).thenThrow(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "Bad Request",
                null, "{\"data\":\"webhook not enabled for app\"}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8));

        assertThatThrownBy(() -> source.subscribe("xqc", received::add))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("webhook not enabled for app");
    }

    private static KickChatEvent event(long broadcasterId, String user, String text) {
        return new KickChatEvent("msg-1", new KickUser(broadcasterId, "xqc", "xqc"),
                new KickUser(1, user, user), text, "2026-12-16T20:00:00Z");
    }
}
