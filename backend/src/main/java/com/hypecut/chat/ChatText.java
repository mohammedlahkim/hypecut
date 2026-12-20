package com.hypecut.chat;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** What a chat message says about the moment. Pure functions: easy to test, and to extend with new words. */
final class ChatText {

    /** Laughing, surprise, joy: English, French, Spanish, and the emotes of Twitch, Kick and their extensions. */
    private static final Pattern REACTION = Pattern.compile("""
            (?<![\\p{L}\\p{N}])(?:lo+l+|lmf?ao+|rofl|(?:ha){2,}h?|(?:ja){2,}|x+d+|mdr+|ptdr+|kek\\w*|lul\\w*|omegalul|icant|\
            pog\\w*|w+|gg+|wtf+|omf?g+|wo+w+|sheesh\\w*|bruh+|holy|insane|crazy|clutch|no\\s+way|let'?s\\s+go+|monka\\w*|\
            jpp|dinguerie|incroyable|oh\\s+mon\\s+dieu|wtfff*)(?![\\p{L}\\p{N}])|[\\x{1F480}\\x{1F602}\\x{1F923}\\x{1F525}\\x{1F62D}\\x{1F631}\\x{1F92F}]""",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern CLIP_CALL = Pattern.compile(
            "^\\W*clip\\W*$|(?<![\\p{L}\\p{N}])clip(?:pe|pez)?\\s+(?:it|that|this|ca|ça|le|moi)(?![\\p{L}\\p{N}])|^\\W*clippez?\\W*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern RAID = Pattern.compile("(?<!\\p{L})raid(?:ers?|s)?(?!\\p{L})", Pattern.CASE_INSENSITIVE);

    /** "1" or "2" in a poll. */
    private static final Pattern VOTE = Pattern.compile("\\d{1,3}");

    private static final Set<String> BOTS = Set.of("nightbot", "streamelements", "streamlabs", "moobot", "fossabot",
            "wizebot", "botrix", "kickbot", "sery_bot", "soundalerts", "pokemoncommunitygame");

    private ChatText() {
    }

    /** Commands, poll votes and bots are activity, but they say nothing about the moment. */
    static boolean isNoise(String user, String text) {
        String trimmed = text.strip();
        return trimmed.isEmpty() || trimmed.startsWith("!") || VOTE.matcher(trimmed).matches()
                || BOTS.contains(user.toLowerCase(Locale.ROOT));
    }

    static boolean isReaction(String text) {
        return REACTION.matcher(text).find() || isClipCall(text);
    }

    /** "CLIP IT": the chat does our job. */
    static boolean isClipCall(String text) {
        return CLIP_CALL.matcher(text).find();
    }

    static boolean mentionsRaid(String text) {
        return RAID.matcher(text).find();
    }

    /** Same text, whatever the case and the spaces: how copy-paste is recognized. */
    static String normalize(String text) {
        return text.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
