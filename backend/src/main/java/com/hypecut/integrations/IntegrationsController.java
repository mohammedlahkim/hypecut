package com.hypecut.integrations;

import com.hypecut.account.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.hypecut.chat.kick.KickApiClient;
import com.hypecut.chat.youtube.YouTubeApiClient;
import com.hypecut.clip.FfmpegClipper;
import com.hypecut.twitch.TwitchAccountService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/integrations → what is set up on this machine, for the Settings page. Never returns secrets. */
@RestController
public class IntegrationsController {

    private final TwitchAccountService twitch;
    private final KickApiClient kick;
    private final YouTubeApiClient youtube;
    private final FfmpegClipper ffmpeg;

    public IntegrationsController(TwitchAccountService twitch, KickApiClient kick, YouTubeApiClient youtube,
                                  FfmpegClipper ffmpeg) {
        this.twitch = twitch;
        this.kick = kick;
        this.youtube = youtube;
        this.ffmpeg = ffmpeg;
    }

    /**
     * @param twitchChat always true: Twitch chat is read anonymously, no key needed
     */
    public record Integrations(boolean twitchChat, TwitchAccountService.Status twitchClips, boolean kickChat,
                               boolean youtubeChat, boolean ffmpeg) {
    }

    @GetMapping("/api/integrations")
    public Integrations integrations(@AuthenticationPrincipal AccountPrincipal me) {
        return new Integrations(true, twitch.status(me.id()), kick.configured(), youtube.configured(), ffmpeg.available());
    }
}
