# Clip now + what happens when chat explodes — design

**Ask (user, 2026-12-20):** "start the Clip now button and the moment choices" (step 2 of the list agreed from the competitor's ad). The how is delegated.

## Why
The detector misses moments the streamer feels, and not every detected moment deserves a video.

## What the user gets
**When chat explodes** (per stream, default VIDEO = today's behaviour). Applies to every automatic clip: clip recorder, OBS, Twitch.
- VIDEO "Make a video": clip + vertical version.
- BIG "Only big moments": the same, for scores of 75 or more. Smaller ones are listed but not clipped.
- SAVE "Save it, I'll pick": the clip is cut, the vertical version waits for a click. The Clips page has a "To pick" filter.
- NONE "Don't clip": the moment is only listed.

**Clip now:** a button on the Highlights card (it stays on screen while scrolling). Saves the 30 seconds before the click, always with a vertical version, whatever the choice above.

## Rules
- A click creates a highlight with `manual = true`, score 0, shown as "You" instead of a score.
- Sources: the clip recorder of the page, an OBS recording in progress (auto-clip on), the connected Twitch account on a live Twitch channel. None of them: 409 with what to turn on, and nothing is created.
- Clicking "Clip" on a listed moment always cuts it: the choice only rules automatic clips.

## Approaches
1. **Manual highlight (picked):** recorder, OBS, Twitch, captions and channel layout work unchanged.
2. A clip without a highlight: no link to the stream, so no layout and no place in the timeline.
3. A separate "marks" table: cleaner name, but every clip path written twice.

## Not now
Clip now from a phone while the recorder runs on a computer; lock screen button (needs the phone app).
