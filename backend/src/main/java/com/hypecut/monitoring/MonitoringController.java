package com.hypecut.monitoring;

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

    public MonitoringController(ChatMonitoringService service) {
        this.service = service;
    }

    @PostMapping
    public MonitoringStatus start(@PathVariable UUID streamId) {
        return service.start(streamId);
    }

    @DeleteMapping
    public MonitoringStatus stop(@PathVariable UUID streamId) {
        return service.stop(streamId);
    }

    @GetMapping
    public MonitoringStatus status(@PathVariable UUID streamId) {
        return service.status(streamId);
    }
}
