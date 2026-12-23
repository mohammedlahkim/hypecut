# Animated captions — design

**Ask (user, 2026-12-23):** captions where each word lights up as it is said, like the ones clippers make in CapCut. Approved as proposed.

## What the user gets
- Three styles: **POP** (capitals, the spoken word is coloured and 8% bigger; default for new clips), **BOX** (the spoken word on a coloured box), **CLASSIC** (as before). Five colours, three positions (top, middle, bottom), live preview.
- Kept for the next clips of the channel, with the layout.
- Lines are still corrected one by one. Same number of words: each keeps its time. Otherwise the time of the line is shared between the words, by length.
- Existing clips stay CLASSIC. "Listen again" writes the captions again with exact word times; it asks first, since it erases corrections.

## How
- Whisper with `max_len=1` gives one word per line; we group them (22 letters, pauses, ends of sentences). A word lasts at least 0.12 s when the line is long enough.
- One ASS event per word. BOX uses two layers: the box, then the text. No new tool.
- The word times are the starts only: a word stays lit until the next one.

## Approaches
1. **One event per word with libass (picked):** nothing to install, same renderer as before.
2. ASS karaoke tags: colour only, no box and no size.
3. Drawing the captions in the browser: slow, and the page must stay open.
