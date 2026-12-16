package com.hypecut.clip;

import com.hypecut.shared.error.BadRequestException;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.shared.error.NotFoundException;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Service
public class ClipService {

    private final ClipRepository repository;
    private final VideoLibrary videos;
    private final ClipWorker worker;
    private final ClipProperties properties;

    public ClipService(ClipRepository repository, VideoLibrary videos, ClipWorker worker, ClipProperties properties) {
        this.repository = repository;
        this.videos = videos;
        this.worker = worker;
        this.properties = properties;
    }

    public List<VideoLibrary.VideoFile> videos() {
        return videos.list();
    }

    /**
     * Records the clip as PENDING and hands it to the background worker. Returns immediately.
     * Not @Transactional on purpose: saveAndFlush commits first, so the worker thread can already read the row.
     */
    public ClipResponse create(CreateClipRequest request) {
        videos.resolve(request.video()); // 400 now if the video does not exist, rather than a FAILED clip later
        if (request.durationSeconds() > properties.maxDurationSeconds()) {
            throw new BadRequestException("A clip is at most %d seconds".formatted(properties.maxDurationSeconds()));
        }
        Clip clip = repository.saveAndFlush(new Clip(request.video(), request.startSeconds(), request.durationSeconds()));
        worker.process(clip.getId()); // @Async: returns at once, FFmpeg runs on the clip thread
        return ClipResponse.from(clip);
    }

    public List<ClipResponse> list() {
        return repository.findAllByOrderByCreatedAtDesc().stream().map(ClipResponse::from).toList();
    }

    public ClipResponse get(UUID id) {
        return ClipResponse.from(find(id));
    }

    /** The MP4 file of a READY clip. */
    public Path file(UUID id) {
        Clip clip = find(id);
        if (clip.getStatus() != ClipStatus.READY) {
            throw new ConflictException("Clip %s is not ready (%s)".formatted(id, clip.getStatus()));
        }
        Path file = properties.outputPath().resolve(clip.getOutputFile());
        if (!Files.isRegularFile(file)) {
            throw new NotFoundException("The file of clip %s was deleted from disk".formatted(id));
        }
        return file;
    }

    private Clip find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Clip %s not found".formatted(id)));
    }
}
