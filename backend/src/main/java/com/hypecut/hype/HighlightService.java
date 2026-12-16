package com.hypecut.hype;

import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class HighlightService {

    private final HighlightRepository repository;
    private final StreamService streamService;

    public HighlightService(HighlightRepository repository, StreamService streamService) {
        this.repository = repository;
        this.streamService = streamService;
    }

    /**
     * Saves a highlight detected in the chat of a Twitch channel.
     * The live stream is registered automatically if nobody did it through the API before.
     */
    @Transactional
    public HighlightResponse record(HypeResult result) {
        UUID streamId = streamService.registerIfAbsent(Platform.TWITCH, SourceType.LIVE, result.channel());
        return HighlightResponse.from(repository.save(new Highlight(streamId, result)));
    }

    /** Highlights of a stream in time order. 404 if the stream does not exist. */
    public List<HighlightResponse> listForStream(UUID streamId) {
        streamService.get(streamId); // throws NotFoundException → 404 for an unknown stream
        return repository.findByStreamIdOrderByDetectedAtAsc(streamId).stream()
                .map(HighlightResponse::from)
                .toList();
    }
}
