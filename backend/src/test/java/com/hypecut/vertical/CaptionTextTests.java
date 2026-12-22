package com.hypecut.vertical;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CaptionTextTests {

    private static CaptionLine line(double start, double end, String text) {
        return new CaptionLine(start, end, text);
    }

    @Test
    void readsWhatWhisperHeard() {
        assertThat(SpeechToText.parse("""
                {"start":0,"end":2680,"text":"Okay chat, watch","language":"en"}
                {"start":2680,"end":2700,"text":"this.","language":"en"}
                some warning of FFmpeg
                {"start":3000,"end":4000,"text":"[Music]","language":"en"}
                {"start":5000,"end":6000,"text":"He said "no way"","language":"en"}
                """)).containsExactly(
                line(0, 2.7, "Okay chat, watch this."), // a word of 20 ms joins the line before
                line(5, 6, "He said \"no way\""));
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
                "Hook", VerticalLayout.Mode.CROP, 30);
        assertThat(ass.lines().filter(l -> l.startsWith("Dialogue"))).containsExactly(
                "Dialogue: 0,0:00:00.00,0:00:05.00,Hook,Hook",
                "Dialogue: 0,0:00:01.50,0:00:30.00,Caption,Hello");
    }

    @Test
    void movesTheCaptionsWithTheNewStart() {
        var lines = List.of(line(0, 4, "cut away"), line(4, 6, "half"), line(8, 9, "inside"), line(20, 21, "after"));
        assertThat(new Trim(5, 15.0).apply(lines)).containsExactly(line(0, 1, "half"), line(3, 4, "inside"));
        assertThat(new Trim(0, null).apply(lines)).isEqualTo(lines);
    }

    @Test
    void neverObeysCommandsTypedInACaption() {
        String ass = AssWriter.write(List.of(line(0, 1, "{\\pos(0,0)}a\\Nb\nDialogue: x")), "", VerticalLayout.Mode.CROP, 30);
        assertThat(ass).endsWith("Caption,\\{\\\u2060pos(0,0)}a\\\u2060Nb Dialogue: x\n");
    }
}
