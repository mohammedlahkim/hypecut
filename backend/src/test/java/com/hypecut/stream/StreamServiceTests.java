package com.hypecut.stream;

import com.hypecut.shared.error.BadRequestException;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.shared.error.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Pure unit test: no Spring context, no database. The repository is a Mockito mock. */
@ExtendWith(MockitoExtension.class)
class StreamServiceTests {

    @Mock
    private StreamRepository repository;

    private StreamService service;

    private static final UUID OWNER = UUID.randomUUID();

    private final CreateStreamRequest request =
            new CreateStreamRequest(Platform.TWITCH, SourceType.LIVE, "some_channel", "Title");

    @BeforeEach
    void setUp() {
        service = new StreamService(repository, event -> { }); // plain constructor call: that's what constructor injection buys us
    }

    @Test
    void createSavesANewStreamBuiltFromTheRequest() {
        when(repository.findByOwnerIdAndPlatformAndSourceTypeAndExternalId(OWNER, Platform.TWITCH, SourceType.LIVE, "some_channel"))
                .thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(Stream.class))).thenAnswer(invocation -> invocation.getArgument(0));

        StreamResponse response = service.create(OWNER, request);

        ArgumentCaptor<Stream> saved = ArgumentCaptor.forClass(Stream.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getExternalId()).isEqualTo("some_channel");
        assertThat(response.platform()).isEqualTo(Platform.TWITCH);
        assertThat(response.title()).isEqualTo("Title");
    }

    @Test
    void createRejectsAnAlreadyRegisteredStreamWithoutSaving() {
        when(repository.findByOwnerIdAndPlatformAndSourceTypeAndExternalId(any(), any(), any(), any()))
                .thenReturn(Optional.of(new Stream(Platform.TWITCH, SourceType.LIVE, "some_channel", null)));

        assertThatThrownBy(() -> service.create(OWNER, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("some_channel");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createTranslatesAConcurrentDuplicateInsertIntoAConflict() {
        when(repository.findByOwnerIdAndPlatformAndSourceTypeAndExternalId(any(), any(), any(), any())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> service.create(OWNER, request))
                .isInstanceOf(ConflictException.class)
                .hasCauseInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void createFromUrlSavesTheStreamDeducedFromTheUrl() {
        when(repository.findByOwnerIdAndPlatformAndSourceTypeAndExternalId(any(), any(), any(), any())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(Stream.class))).thenAnswer(invocation -> invocation.getArgument(0));

        StreamResponse response = service.createFromUrl(OWNER,
                new CreateStreamFromUrlRequest("https://www.twitch.tv/videos/123456", "Finale"));

        assertThat(response.platform()).isEqualTo(Platform.TWITCH);
        assertThat(response.sourceType()).isEqualTo(SourceType.VOD);
        assertThat(response.externalId()).isEqualTo("123456");
        assertThat(response.title()).isEqualTo("Finale");
    }

    @Test
    void createFromUrlRejectsUnsupportedUrlWithoutTouchingTheDatabase() {
        assertThatThrownBy(() -> service.createFromUrl(OWNER, new CreateStreamFromUrlRequest("https://dailymotion.com/x", null)))
                .isInstanceOf(BadRequestException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void anotherAccountsStreamLooksLikeAnUnknownOne() {
        Stream alices = new Stream(OWNER, Platform.TWITCH, SourceType.LIVE, "alice_channel", null);
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(alices));

        assertThat(service.requireOwned(OWNER, id).externalId()).isEqualTo("alice_channel");
        assertThatThrownBy(() -> service.requireOwned(UUID.randomUUID(), id))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(id.toString());
    }

    @Test
    void createKeepsTheOwner() {
        when(repository.findByOwnerIdAndPlatformAndSourceTypeAndExternalId(any(), any(), any(), any())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(Stream.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(OWNER, request);

        ArgumentCaptor<Stream> saved = ArgumentCaptor.forClass(Stream.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getOwnerId()).isEqualTo(OWNER);
    }

    @Test
    void getThrowsNotFoundForUnknownId() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(id.toString());
    }
}
