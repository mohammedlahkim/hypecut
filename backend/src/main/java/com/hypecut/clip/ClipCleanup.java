package com.hypecut.clip;

import com.hypecut.account.AccountDeletingEvent;
import com.hypecut.shared.error.ConflictException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Videos fill a disk quickly: deletes those of a deleted account and, on a server, the old ones. */
@Component
public class ClipCleanup {

    private static final Logger log = LoggerFactory.getLogger(ClipCleanup.class);

    private final ClipRepository repository;
    private final ClipService clips;
    private final int keepDays;

    ClipCleanup(ClipRepository repository, ClipService clips, @Value("${hypecut.clips.keep-days:0}") int keepDays) {
        this.repository = repository;
        this.clips = clips;
        this.keepDays = keepDays;
    }

    /** 0 = clips are kept until the user deletes them. */
    public int keepDays() {
        return keepDays;
    }

    @Scheduled(cron = "0 15 4 * * *")
    void deleteOldClips() {
        if (keepDays <= 0) {
            return;
        }
        List<Clip> old = repository.findByCreatedAtBefore(Instant.now().minus(Duration.ofDays(keepDays)));
        for (Clip clip : old) {
            try {
                clips.delete(clip.getId());
            } catch (RuntimeException e) {
                log.warn("Old clip {} kept: {}", clip.getId(), e.getMessage()); // tried again tomorrow
            }
        }
        log.info("{} clips older than {} days checked", old.size(), keepDays);
    }

    @EventListener
    void onAccountDeleting(AccountDeletingEvent event) {
        List<Clip> all = repository.findByOwnerIdOrderByCreatedAtDesc(event.accountId());
        if (all.stream().anyMatch(c -> c.getStatus() == ClipStatus.PENDING || c.getStatus() == ClipStatus.PROCESSING)) {
            throw new ConflictException("A clip is still being made. Try again in a minute.");
        }
        all.forEach(clip -> clips.delete(clip.getId()));
    }
}
