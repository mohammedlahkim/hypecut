package com.hypecut.monitoring;

import com.hypecut.account.AccountPrincipal;
import com.hypecut.stream.StreamService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Start / stop / check the live chat monitoring of a stream. */
@RestController
@RequestMapping("/api/streams/{streamId}/monitoring")
public class MonitoringController {

    private final ChatMonitoringService service;
    private final StreamService streams;

    public MonitoringController(ChatMonitoringService service, StreamService streams) {
        this.service = service;
        this.streams = streams;
    }

    @PostMapping
    public MonitoringStatus start(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId) {
        streams.requireOwned(me.id(), streamId);
        return service.start(streamId, me.id());
    }

    @DeleteMapping
    public MonitoringStatus stop(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId) {
        streams.requireOwned(me.id(), streamId);
        return service.stop(streamId);
    }

    @GetMapping
    public MonitoringStatus status(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId) {
        streams.requireOwned(me.id(), streamId);
        return service.status(streamId);
    }
}
