# Ready-to-post clips Implementation Plan

**Goal:** every clip gets an editable vertical version with captions and a hook.
**Architecture:** table `vertical_clips` (key = clip id) + layout columns on it and on `stream_layouts`. `VerticalWorker` runs on the existing single clip thread: transcribe → write ASS → render. An Angular page edits it.
**Tech Stack:** Spring Boot 4, Liquibase, FFmpeg 8+ (whisper, libass), Angular.
**Spec:** docs/superpowers/specs/2026-12-20-ready-to-post-clips-design.md

## Global Constraints
- Output 1080×1920 H.264/AAC. Camera 1080×640, game 1080×1280. Hook: first 5 s, ≤ 100 chars. Caption line ≤ 200 chars, ≤ 300 lines.
- FFmpeg arguments stay a list; filter files are opened by bare name from the process folder (no path escaping).
- No Claude attribution in commits.

## Review Focus
- Clip without sound → vertical without captions, note shown (Task 1).
- `{\pos}` or line breaks typed in a caption → shown as text, not obeyed (Task 1).
- Very narrow or odd-sized source → still 1080×1920 (Task 1).
- Saving while it is being made → 409, nothing lost (Task 2).
- Old file still playing in the browser while re-rendering (Windows lock) → new file name each time (Task 2).

### Task 1: Media core
- [x] `VerticalLayout(mode, cropX, camX, camY, camWidth)` validated; `CaptionLine(double start, double end, String text)`; `HookSuggester.suggest(lines, fromHighlight)`; `AssWriter.write(lines, hook, duration)`; `SpeechToText.transcribe(Path)` ; `FfmpegVertical.render(input, layout, ass, output)`
- [x] Unit tests + real-FFmpeg tests for each Review Focus line; commit
### Task 2: Data, worker, API
- [x] Migration 008; `GET /api/clips/{id}/vertical`, `PUT` (save + render, 202), `GET .../vertical/file`; automatic creation after a cut; cleanup on delete; recovery at startup
- [x] Integration tests; commit
### Task 3: Editor page
- [x] `/app/clips/:id/vertical`, live canvas preview, links from Clips and Stream pages; tests; commit
### Task 4: Real run
- [x] Model download script, README, full run against real backend and browser; commit
