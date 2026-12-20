package com.hypecut.hype;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface HighlightRepository extends JpaRepository<Highlight, UUID> {

    /** The timeline of a stream. Served by the ix_highlights_stream_detected_at index. */
    List<Highlight> findByStreamIdOrderByDetectedAtAsc(UUID streamId);

    /** The last opinions of the user about detected moments (HighlightTuning.MEMORY of them). */
    List<Highlight> findTop30ByStreamIdAndGoodIsNotNullAndManualFalseOrderByDetectedAtDesc(UUID streamId);
}
