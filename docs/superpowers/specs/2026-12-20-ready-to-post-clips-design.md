# Ready-to-post clips — design

**Ask (user, 2026-12-20):** match what a competitor's ad shows, one project at a time; first "ready-to-post clips". The user approved this first step, own streams first, and hands over the how.

## Why
A 16:9 clip is not postable on TikTok or Shorts. A streamer wants a vertical video with captions and a title, without an editor.

## What the user gets
- Every clip that becomes READY also gets a vertical MP4 (1080×1920), made in the background.
- An editor page per clip: layout, hook, caption lines, live preview, Save, Download.
- **Layouts:** CROP (a 9:16 window of the picture, movable left/right) and FACECAM (camera on top 1080×640, game below 1080×1280). Camera = left, top, width, as fractions of the picture; its height follows from the 27:16 shape.
- "Use for the next clips of this channel" keeps the layout on the stream. Default: CROP, centred.
- **Captions:** made on this computer by FFmpeg's whisper filter, language detected. Each line can be corrected, or captions turned off.
- **Hook:** white box at the top for the first 5 s. Suggested, editable, can be empty.

## Rules
- Hook suggestion: the last caption sentence of 2–8 words ending in ! or ?; else "Chat went wild" for a highlight clip; else none.
- No speech model, no sound or a failed transcription: the vertical clip is still made, with a note saying why there are no captions.
- A vertical being made cannot be edited or have its clip deleted (409). One interrupted by a restart becomes FAILED and can be saved again.
- Other accounts get 404. User text never reaches a command line: it goes in a file, escaped.

## Approaches
1. **FFmpeg whisper + libass (picked):** nothing new to install but a model file (488 MB), free per clip, private. Measured: 10–13 s for 15 s of speech on this computer.
2. Cloud transcription: faster, but costs per clip and sends audio out.
3. Rendering in the browser: no server load, but slow and the page must stay open.

## Not now
Hooks in the user's own style, animated word-by-word captions, automatic facecam detection, posting.
