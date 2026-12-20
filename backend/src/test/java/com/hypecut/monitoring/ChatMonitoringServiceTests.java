package com.hypecut.monitoring;

import com.hypecut.account.AccountService;
import com.hypecut.chat.ChatActivityAggregator;
import com.hypecut.shared.error.PaymentRequiredException;
import com.hypecut.chat.ChatActivityAggregator.StreamActivity;
import com.hypecut.chat.ChatMessage;
import com.hypecut.chat.ChatSource;
import com.hypecut.shared.error.BadRequestException;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamResponse;
import com.hypecut.stream.StreamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Uses a fake Twitch chat: we push messages by hand instead of connecting to Twitch. */
class ChatMonitoringServiceTests {

    private static final UUID LIVE_ID = UUID.randomUUID();
    private static final UUID VOD_ID = UUID.randomUUID();
    private static final UUID KICK_ID = UUID.randomUUID();

    private static final UUID OWNER = UUID.randomUUID();

    private final StreamService streamService = mock(StreamService.class);
    private final AccountService accounts = mock(AccountService.class);
    private final ChatActivityAggregator aggregator = new ChatActivityAggregator();
    private final FakeTwitchChat twitch = new FakeTwitchChat();
    private ChatMonitoringService service;

    @BeforeEach
    void setUp() {
        when(streamService.get(LIVE_ID)).thenReturn(stream(LIVE_ID, Platform.TWITCH, SourceType.LIVE));
        when(streamService.get(VOD_ID)).thenReturn(stream(VOD_ID, Platform.TWITCH, SourceType.VOD));
        when(streamService.get(KICK_ID)).thenReturn(stream(KICK_ID, Platform.KICK, SourceType.LIVE));
        service = new ChatMonitoringService(streamService, aggregator, List.of(twitch), accounts);
    }

    @Test
    void messagesOfAMonitoredStreamAreCountedUnderItsId() {
        service.start(LIVE_ID, OWNER);
        twitch.say("alice");
        twitch.say("bob");

        assertThat(aggregator.drain()).containsExactly(new StreamActivity(LIVE_ID, "xqc", 2, 2, 5, 2, 0, false));
        assertThat(service.status(LIVE_ID).active()).isTrue();
    }

    @Test
    void startingTwiceOpensOnlyOneConnection() {
        service.start(LIVE_ID, OWNER);
        service.start(LIVE_ID, OWNER);

        assertThat(twitch.connections).isEqualTo(1);
    }

    @Test
    void stopClosesTheConnection() {
        service.start(LIVE_ID, OWNER);

        assertThat(service.stop(LIVE_ID).active()).isFalse();
        assertThat(twitch.closed).isTrue();
        assertThat(service.status(LIVE_ID).active()).isFalse();
    }

    @Test
    void watchingANewStreamCostsOneTryButWatchingItAgainDoesNot() {
        service.start(LIVE_ID, OWNER);
        service.start(LIVE_ID, OWNER);

        verify(accounts, times(1)).useTry(OWNER);
    }

    @Test
    void withoutTriesOrPlanTheChatIsNotOpened() {
        doThrow(new PaymentRequiredException("no tries")).when(accounts).useTry(OWNER);

        assertThatThrownBy(() -> service.start(LIVE_ID, OWNER)).isInstanceOf(PaymentRequiredException.class);
        assertThat(service.status(LIVE_ID).active()).isFalse();
    }

    @Test
    void aChatThatFailsToOpenCostsNoTry() {
        twitch.failNext = true; // e.g. a YouTube video that is not live

        assertThatThrownBy(() -> service.start(LIVE_ID, OWNER)).isInstanceOf(BadRequestException.class);

        verifyNoInteractions(accounts);
    }

    @Test
    void whenTheTriesAreUsedTheChatJustOpenedIsClosedAgain() {
        doThrow(new PaymentRequiredException("no tries")).when(accounts).useTry(OWNER);

        assertThatThrownBy(() -> service.start(LIVE_ID, OWNER)).isInstanceOf(PaymentRequiredException.class);

        assertThat(twitch.closed).isTrue();
    }

    @Test
    void aStreamThatCannotBeWatchedCostsNoTry() {
        assertThatThrownBy(() -> service.start(VOD_ID, OWNER)).isInstanceOf(BadRequestException.class);

        verifyNoInteractions(accounts);
    }

    @Test
    void aVodHasNoLiveChat() {
        assertThatThrownBy(() -> service.start(VOD_ID, OWNER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("LIVE");
    }

    @Test
    void aPlatformWithoutChatSourceIsRefusedClearly() {
        assertThatThrownBy(() -> service.start(KICK_ID, OWNER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("KICK");
    }

    private static StreamResponse stream(UUID id, Platform platform, SourceType sourceType) {
        return new StreamResponse(id, platform, sourceType, "xqc", null, Instant.now(), Instant.now(), null, null, false, com.hypecut.stream.MomentAction.VIDEO);
    }

    /** Pretends to be Twitch: remembers the listener so the test can "send" chat messages. */
    private static final class FakeTwitchChat implements ChatSource {
        private final List<Consumer<ChatMessage>> listeners = new ArrayList<>();
        private int connections;
        private boolean closed;
        private boolean failNext;

        @Override
        public Platform platform() {
            return Platform.TWITCH;
        }

        @Override
        public ChatSubscription subscribe(String channel, Consumer<ChatMessage> onMessage) {
            if (failNext) {
                throw new BadRequestException("This video is not live");
            }
            connections++;
            listeners.add(onMessage);
            return () -> closed = true;
        }

        void say(String user) {
            listeners.forEach(listener -> listener.accept(new ChatMessage("xqc", user, "KEKW", Instant.now())));
        }
    }
}
