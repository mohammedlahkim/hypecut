package com.hypecut.publish;

import com.hypecut.vertical.VerticalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

/** Sends the videos, one after the other, in the background. */
@Component
class PublishWorker {

    private static final Logger log = LoggerFactory.getLogger(PublishWorker.class);

    private final PublicationRepository repository;
    private final PublishAccounts accounts;
    private final VerticalService verticals;

    PublishWorker(PublicationRepository repository, PublishAccounts accounts, VerticalService verticals) {
        this.repository = repository;
        this.accounts = accounts;
        this.verticals = verticals;
    }

    @Async(PublishConfig.PUBLISH_EXECUTOR)
    void send(UUID publicationId) {
        Publication publication = repository.findById(publicationId).orElse(null);
        if (publication == null) {
            return; // the clip was deleted meanwhile
        }
        publication.sending();
        publication = repository.save(publication);
        try {
            String token = accounts.accessToken(publication.getOwnerId(), publication.getPlatform());
            publication.done(accounts.publisher(publication.getPlatform())
                    .send(token, verticals.file(publication.getClipId()), publication.post()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            publication.failed("HYPECLUTCH was stopped while sending. Check the platform before trying again.");
        } catch (Publisher.RefusedException e) {
            publication.failed(e.getMessage());
        } catch (RestClientResponseException e) {
            log.warn("{} refused a video: {} {}", publication.getPlatform(), e.getStatusCode(), e.getResponseBodyAsString());
            publication.failed("The platform refused the video (error %d). Try again, or connect your account again in Settings."
                    .formatted(e.getStatusCode().value()));
        } catch (Exception e) {
            log.warn("Could not send a video to {}", publication.getPlatform(), e);
            publication.failed("The video could not be sent. Check the platform before trying again.");
        }
        if (repository.existsById(publicationId)) {
            repository.save(publication);
        }
    }
}
