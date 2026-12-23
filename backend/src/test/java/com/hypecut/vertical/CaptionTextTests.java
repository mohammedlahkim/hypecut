package com.hypecut.vertical;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CaptionTextTests {

    private static CaptionLine line(double start, double end, String text) {
        return new CaptionLine(start, end, text);
    }

    private static final CaptionLook CLASSIC = look(CaptionLook.Style.CLASSIC);

    private static CaptionLook look(CaptionLook.Style style) {
        return new CaptionLook(style, CaptionLook.Color.GREEN, CaptionLook.Position.BOTTOM);
    }

    private static String heard(int start, int end, String text) {
        return "{\"start\":%d,\"end\":%d,\"text\":\"%s\",\"language\":\"en\"}\n".formatted(start, end, text);
    }

    @Test
    void readsWhatWhisperHeard() {
        assertThat(SpeechToText.parse(heard(0, 500, "Okay") + heard(500, 1000, "chat,") + "some warning of FFmpeg\n"
                + heard(1000, 1500, "watch") + heard(1500, 2000, "this") + heard(2000, 2100, "again.") // too long, but too short alone
                + heard(3000, 3500, "[upbeat") + heard(3500, 4000, "music]")
                + heard(5000, 5500, "\"no") + heard(5500, 6000, "way\"") + heard(6000, 6100, "?"))).containsExactly(
                new CaptionLine(0, 2.1, "Okay chat, watch this again.", List.of(0.0, 0.5, 1.0, 1.5, 1.98)),
                new CaptionLine(5, 6.1, "\"no way\"\u00a0?", List.of(5.0, 5.5)));
    }

    @Test
    void givesEachWordTheTimeToBeSeen() {
        assertThat(SpeechToText.parse(heard(0, 400, "watch,") + heard(400, 420, "I") + heard(420, 1000, "could")))
                .containsExactly(new CaptionLine(0, 1, "watch, I could", List.of(0.0, 0.4, 0.52)));
    }

    @Test
    void aCorrectedLineKeepsTheTimesOfItsWords() {
        assertThat(new CaptionLine(1, 3, "No whey", List.of(1.0, 2.5)).wordStarts()).containsExactly(1.0, 2.5);
        assertThat(new CaptionLine(0, 4, "a bbb a", List.of(1.0, 2.5)).wordStarts()).containsExactly(0.0, 1.0, 3.0); // shared
        assertThat(new CaptionLine(1, 2, "a b", List.of(-5.0, 99.0)).wordStarts()).containsExactly(1.0, 2.0);
    }

    @Test
    void remembersTheTimesOfTheWords() {
        var converter = new CaptionLinesConverter();
        var lines = List.of(new CaptionLine(1, 3, "No way", List.of(1.0, 2.5)), line(3, 4, "old"));
        assertThat(converter.convertToEntityAttribute(converter.convertToDatabaseColumn(lines))).isEqualTo(lines);
    }

    @Test
    void lightsEachWordInTurn() {
        var lines = List.of(new CaptionLine(1, 3, "No way", List.of(1.0, 2.5)));
        assertThat(AssWriter.write(lines, "", VerticalLayout.Mode.CROP, 30, look(CaptionLook.Style.POP))).endsWith("""
                Dialogue: 0,0:00:01.00,0:00:02.50,Pop,{\\1c&H1FFFB4&\\fscx108\\fscy108}NO{\\1c&HFFFFFF&\\fscx100\\fscy100} WAY
                Dialogue: 0,0:00:02.50,0:00:03.00,Pop,NO {\\1c&H1FFFB4&\\fscx108\\fscy108}WAY{\\1c&HFFFFFF&\\fscx100\\fscy100}
                """);
        assertThat(AssWriter.write(lines, "", VerticalLayout.Mode.CROP, 2, look(CaptionLook.Style.BOX)).lines()
                .filter(l -> l.startsWith("Dialogue"))).hasSize(2).allMatch(l -> l.contains("0:00:01.00,0:00:02.00")); // cut at the end
    }

    @Test
    void suggestsTheLastShortReactionAsTheHook() {
        var lines = List.of(line(0, 1, "Watch this. No way"), line(1, 2, "that worked! Did you"), line(2, 3, "see that? Clip it now."));
        assertThat(HookSuggester.suggest(lines, true)).isEqualTo("Did you see that?");
        assertThat(HookSuggester.suggest(List.of(line(0, 1, "Hello.")), true)).isEqualTo("Chat went wild");
        assertThat(HookSuggester.suggest(List.of(line(0, 1, "What?")), false)).isEmpty(); // one word says nothing
    }

    @Test
    void writesTheTextsWithTheirTimes() {
        String ass = AssWriter.write(List.of(line(1.5, 99, "Hello"), line(40, 41, "too late"), line(2, 3, " ")),
                "Hook", VerticalLayout.Mode.CROP, 30, CLASSIC);
        assertThat(ass.lines().filter(l -> l.startsWith("Dialogue"))).containsExactly(
                "Dialogue: 0,0:00:00.00,0:00:05.00,Hook,Hook",
                "Dialogue: 0,0:00:01.50,0:00:30.00,Caption,Hello");
    }

    @Test
    void movesTheCaptionsWithTheNewStart() {
        var lines = List.of(line(0, 4, "cut away"), line(4, 6, "half"), line(8, 9, "inside"), line(20, 21, "after"));
        assertThat(new Trim(5, 15.0).apply(lines)).containsExactly(new CaptionLine(0, 1, "half", List.of(0.0)), new CaptionLine(3, 4, "inside", List.of(3.0)));
        assertThat(new Trim(0, null).apply(lines)).isEqualTo(lines);
    }

    @Test
    void neverObeysCommandsTypedInACaption() {
        String ass = AssWriter.write(List.of(line(0, 1, "{\\pos(0,0)}a\\Nb\nDialogue: x")), "", VerticalLayout.Mode.CROP, 30, CLASSIC);
        assertThat(ass).endsWith("Caption,\\{\\\u2060pos(0,0)}a\\\u2060Nb Dialogue: x\n");
    }
}
