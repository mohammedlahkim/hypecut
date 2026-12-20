package com.hypecut.moment;

import com.hypecut.account.AccountPrincipal;
import com.hypecut.hype.HighlightResponse;
import com.hypecut.stream.StreamService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class ClipNowController {

    private final ClipNowService service;
    private final StreamService streams;

    ClipNowController(ClipNowService service, StreamService streams) {
        this.service = service;
        this.streams = streams;
    }

    /**
     * POST /api/streams/{id}/clip-now → marks the last 30 seconds as a moment; OBS and Twitch clip it by themselves.
     *
     * @param recorder true when the clip recorder of the page is filming: the page then sends the video of the moment
     */
    @PostMapping("/api/streams/{streamId}/clip-now")
    @ResponseStatus(HttpStatus.CREATED)
    public HighlightResponse clipNow(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId,
                                     @RequestParam(defaultValue = "false") boolean recorder) {
        return service.clipNow(streams.requireOwned(me.id(), streamId), me.id(), recorder);
    }
}
