package com.hypecut.stream;

import com.hypecut.shared.error.BadRequestException;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Turns a URL pasted by a user into the (platform, sourceType, externalId) triple that identifies a stream.
 * <p>
 * Pure function, no I/O: it only reads the URL's shape, it never calls Twitch or YouTube.
 * Supported:
 * <ul>
 *   <li>{@code twitch.tv/<channel>} → TWITCH / LIVE / channel (lowercased)</li>
 *   <li>{@code twitch.tv/videos/<id>} → TWITCH / VOD / id</li>
 *   <li>{@code youtube.com/live/<id>} → YOUTUBE / LIVE / id</li>
 *   <li>{@code youtube.com/watch?v=<id>}, {@code youtu.be/<id>} → YOUTUBE / VOD / id</li>
 * </ul>
 * Limitation: a {@code watch?v=} URL looks the same whether the video is live or not. We assume VOD here;
 * once the YouTube API integration exists, it will tell us the real status.
 */
public final class StreamUrlParser {

    // Twitch login rules: 1-25 chars, letters, digits, underscore.
    private static final Pattern TWITCH_CHANNEL = Pattern.compile("[A-Za-z0-9_]{1,25}");
    private static final Pattern TWITCH_VIDEO_ID = Pattern.compile("\\d{1,20}");
    // YouTube video ids are always 11 chars of base64url.
    private static final Pattern YOUTUBE_VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");

    // Twitch pages that look like twitch.tv/<something> but are not channels.
    private static final Set<String> TWITCH_RESERVED_PATHS = Set.of(
            "directory", "videos", "settings", "search", "downloads", "jobs", "turbo", "login", "signup",
            "subscriptions", "inventory", "wallet", "friends", "messages", "drops", "prime", "p");

    private StreamUrlParser() {
    }

    public static ParsedStreamUrl parse(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw invalid(rawUrl, "URL is empty");
        }
        URI uri = toUri(rawUrl.strip());
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        String[] segments = pathSegments(uri);

        return switch (host) {
            case "twitch.tv", "www.twitch.tv", "m.twitch.tv" -> parseTwitch(rawUrl, segments);
            case "youtube.com", "www.youtube.com", "m.youtube.com" -> parseYoutube(rawUrl, segments, uri.getRawQuery());
            case "youtu.be" -> youtube(rawUrl, SourceType.VOD, segments.length == 1 ? segments[0] : null);
            default -> throw invalid(rawUrl, "only Twitch and YouTube URLs are supported");
        };
    }

    private static ParsedStreamUrl parseTwitch(String rawUrl, String[] segments) {
        if (segments.length == 2 && segments[0].equals("videos") && TWITCH_VIDEO_ID.matcher(segments[1]).matches()) {
            return new ParsedStreamUrl(Platform.TWITCH, SourceType.VOD, segments[1]);
        }
        if (segments.length == 1
                && TWITCH_CHANNEL.matcher(segments[0]).matches()
                && !TWITCH_RESERVED_PATHS.contains(segments[0].toLowerCase(Locale.ROOT))) {
            // Twitch logins are case-insensitive: normalize so "Kamet0" and "kamet0" are the same stream (unique key).
            return new ParsedStreamUrl(Platform.TWITCH, SourceType.LIVE, segments[0].toLowerCase(Locale.ROOT));
        }
        throw invalid(rawUrl, "expected twitch.tv/<channel> or twitch.tv/videos/<id>");
    }

    private static ParsedStreamUrl parseYoutube(String rawUrl, String[] segments, String rawQuery) {
        if (segments.length == 1 && segments[0].equals("watch")) {
            return youtube(rawUrl, SourceType.VOD, queryParam(rawQuery, "v"));
        }
        if (segments.length == 2 && segments[0].equals("live")) {
            return youtube(rawUrl, SourceType.LIVE, segments[1]);
        }
        throw invalid(rawUrl, "expected a YouTube video URL (watch?v=..., youtu.be/..., or youtube.com/live/...)");
    }

    private static ParsedStreamUrl youtube(String rawUrl, SourceType sourceType, String videoId) {
        if (videoId == null || !YOUTUBE_VIDEO_ID.matcher(videoId).matches()) {
            throw invalid(rawUrl, "missing or malformed YouTube video id");
        }
        return new ParsedStreamUrl(Platform.YOUTUBE, sourceType, videoId); // case-sensitive: keep as is
    }

    private static URI toUri(String url) {
        // Users often paste "twitch.tv/xyz" without the scheme.
        String withScheme = url.contains("://") ? url : "https://" + url;
        try {
            URI uri = new URI(withScheme);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) {
                throw invalid(url, "only http(s) URLs are supported");
            }
            return uri;
        } catch (URISyntaxException e) {
            throw invalid(url, "malformed URL");
        }
    }

    private static String[] pathSegments(URI uri) {
        String path = uri.getPath() == null ? "" : uri.getPath();
        String trimmed = path.replaceAll("^/+|/+$", ""); // ignore leading/trailing slashes
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/+");
    }

    private static String queryParam(String rawQuery, String name) {
        if (rawQuery == null) {
            return null;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && pair.substring(0, eq).equals(name)) {
                return pair.substring(eq + 1);
            }
        }
        return null;
    }

    private static BadRequestException invalid(String url, String reason) {
        return new BadRequestException("Unsupported stream URL '%s': %s".formatted(url, reason));
    }

    /** What the URL tells us about the stream. */
    public record ParsedStreamUrl(Platform platform, SourceType sourceType, String externalId) {
    }
}
