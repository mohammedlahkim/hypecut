package com.hypecut.vertical;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;

/** The speech recognition model (a file of the whisper.cpp project, see scripts/get-caption-model.ps1). */
@ConfigurationProperties("hypecut.captions")
public record CaptionProperties(@DefaultValue("../models/ggml-small.bin") String model) {

    Path modelPath() {
        return Path.of(model).toAbsolutePath().normalize();
    }
}
