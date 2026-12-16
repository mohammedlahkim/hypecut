package com.hypecut.hype;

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

    /** Saves a highlight detected in the chat of a monitored stream. */
    @Transactional
    public HighlightResponse record(HypeResult result) {
        return HighlightResponse.from(repository.save(new Highlight(result.streamId(), result)));
    }

    /** Highlights of a stream in time order. 404 if the stream does not exist. */
    public List<HighlightResponse> listForStream(UUID streamId) {
        streamService.get(streamId); // throws NotFoundException → 404 for an unknown stream
        return repository.findByStreamIdOrderByDetectedAtAsc(streamId).stream()
                .map(HighlightResponse::from)
                .toList();
    }
}
