package com.hypecut.twitch;

import com.hypecut.shared.error.BadRequestException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/twitch")
public class TwitchController {

    private final TwitchAccountService accounts;
    private final TwitchProperties properties;

    public TwitchController(TwitchAccountService accounts, TwitchProperties properties) {
        this.accounts = accounts;
        this.properties = properties;
    }

    @GetMapping
    public TwitchAccountService.Status status() {
        return accounts.status();
    }

    /** Opened by the "Connect Twitch" button: 302 to Twitch's consent page. */
    @GetMapping("/login")
    public ResponseEntity<Void> login() {
        return redirect(URI.create(accounts.startLogin()));
    }

    /** Twitch sends the browser back here; we finish the login and go back to the settings page. */
    @GetMapping("/callback")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
                                         @RequestParam(required = false) String state,
                                         @RequestParam(required = false) String error) {
        UriComponentsBuilder back = UriComponentsBuilder.fromUriString(properties.frontendUrl()).path("/settings");
        if (error != null || code == null) {
            back.queryParam("twitch", "error").queryParam("reason", error == null ? "no code" : error);
        } else {
            try {
                accounts.finishLogin(code, state);
                back.queryParam("twitch", "connected");
            } catch (BadRequestException e) {
                back.queryParam("twitch", "error").queryParam("reason", e.getMessage());
            } catch (RuntimeException e) {
                back.queryParam("twitch", "error").queryParam("reason", "Twitch login failed");
            }
        }
        return redirect(back.encode().build().toUri());
    }

    public record AutoClipRequest(boolean enabled) {
    }

    @PutMapping("/auto-clip")
    public TwitchAccountService.Status autoClip(@RequestBody AutoClipRequest request) {
        return accounts.setAutoClip(request.enabled());
    }

    @DeleteMapping("/connection")
    public TwitchAccountService.Status disconnect() {
        return accounts.disconnect();
    }

    private static ResponseEntity<Void> redirect(URI location) {
        return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
    }
}
