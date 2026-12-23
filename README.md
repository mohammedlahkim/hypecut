# HYPECLUTCH

**Find the best moments of a live stream by watching its chat — then clip them.**

HYPECLUTCH reads the live chat of **Twitch, Kick and YouTube** streams, scores how "hyped" the chat is every 5 seconds,
flags the moments where it explodes as **highlights**, and turns them into **clips**: cut with **FFmpeg** from your own
recording, or created as **official Twitch clips** automatically while the stream is live.

<!-- Screenshots: put them in docs/ and reference them here, e.g. ![Dashboard](docs/dashboard.png) -->

## Features

| | |
|---|---|
| **Live chat ingestion** | Twitch (IRC over WebSocket), Kick (official webhooks, RSA-signed), YouTube (Data API v3 polling) behind one `ChatSource` interface |
| **Hype score** | Messages and unique chatters per 5 s window compared to the stream's own rolling baseline (2 min) → score 0–100 |
| **Highlights** | Score ≥ 50 with enough activity, cooldown and warm-up to avoid false positives; saved in PostgreSQL |
| **Better moments** | Laughs and hype emotes (LOL, KEKW, W...) and "clip it" calls count more; spam, copy-paste and raids are ignored |
| **👍 / 👎** | Rate each moment: after 5 ratings, a stream learns the score its moments need (50 to 75) |
| **Hype Zone** | One player that switches by itself to the watched stream whose chat is the hottest |
| **Live dashboard** | Overview with real stats and hype activity, stream page with player, live hype meter, chart (Server-Sent Events) and highlights timeline, clip library with filters and player |
| **FFmpeg clips** | Cut any part of a local video, or **one click per highlight** from your linked recording (OBS file names give the start time) |
| **Vertical clips** | A 1080×1920 version of your clips for TikTok and Shorts: camera + game or one picture, **captions written on this computer** (Whisper) that light up word by word, and a hook. Choose where it starts and ends. All editable |
| **Clip now** | One button saves the last 30 seconds, from the clip recorder, OBS or Twitch |
| **When chat explodes** | Your choice for each stream: make a video, only the big moments (score 75+), save the clip and pick later, or do not clip |
| **Posting** | Send a vertical clip to **YouTube Shorts** (private, unlisted or public) or as a **TikTok draft**, only when you click |
| **Accounts** | Forgotten password by email, account deletion, privacy policy and terms pages |
| **Official Twitch clips** | Connect your Twitch account (OAuth 2): each highlight on a live Twitch channel creates a real Twitch clip |

## Architecture

```mermaid
flowchart LR
    subgraph Platforms
        TW[Twitch chat<br/>IRC WebSocket]
        KI[Kick<br/>webhooks]
        YT[YouTube<br/>Data API]
    end

    subgraph Backend["Backend — Spring Boot 4 / Java 25"]
        CS[ChatSource<br/>Twitch · Kick · YouTube]
        AG[ChatActivityAggregator<br/>5 s windows]
        HD[HypeDetector<br/>score + highlight]
        HL[(PostgreSQL<br/>streams · highlights · clips)]
        SSE[SSE live feed]
        FF[ClipWorker<br/>FFmpeg, async]
        TC[TwitchAutoClipper<br/>Helix API, async]
    end

    UI[Angular 21 dashboard]

    TW -- pull --> CS
    KI -- push --> CS
    YT -- poll --> CS
    CS --> AG --> HD
    HD --> HL
    HD --> SSE --> UI
    HD -. HighlightDetectedEvent .-> TC
    UI -- REST --> FF --> HL
```

**Three ways to receive a chat**, one interface:
- **Twitch — pull, connection kept open:** we join the IRC chat over a WebSocket as an anonymous viewer.
- **Kick — push:** Kick calls our webhook for every message; each call is verified with Kick's RSA public key.
- **YouTube — polling:** we ask for new messages at the pace YouTube sets (quota-aware).

The aggregator, detector, database and dashboard never know which platform a message came from.

## Tech stack

- **Backend:** Java 25, Spring Boot 4 (Web MVC, Data JPA, Validation, Actuator), Liquibase, PostgreSQL 18, Redis 8
- **Frontend:** Angular 21 (standalone components, signals, zoneless), Chart.js, Server-Sent Events, Lucide icons, Inter; custom dark design system (SCSS tokens), accessible (WCAG AA contrast, keyboard, reduced motion)
- **Video:** FFmpeg (H.264/AAC, `-ss` input seeking, `+faststart`), HTTP Range streaming
- **Integrations:** Twitch IRC + Helix + OAuth 2, Kick public API + webhooks, YouTube Data API v3
- **Tests:** JUnit 5, Mockito, AssertJ, Testcontainers (real PostgreSQL), MockRestServiceServer, Vitest (125 backend + 33 frontend tests)

## Run it locally (Windows)

Requirements: **Docker Desktop**, **JDK 25**, **Node.js 22+**, **FFmpeg** (`winget install Gyan.FFmpeg`).

```powershell
copy .env.example .env      # then fill in the values (database password at least)
.\scripts\start-dev.ps1     # starts databases, backend, website (and ngrok for Kick)
```

Open **http://localhost:4200**, paste a stream link (`https://www.twitch.tv/<channel>`) and click **Watch the chat**.

<details>
<summary>Manual start / optional integrations</summary>

```powershell
docker compose up -d                          # PostgreSQL + Redis
cd backend;  .\mvnw.cmd spring-boot:run       # http://localhost:8080
cd frontend; npm install; npm start           # http://localhost:4200
```

| Feature | What to put in `.env` |
|---|---|
| Twitch chat | nothing |
| Kick chat | `KICK_CLIENT_ID`, `KICK_CLIENT_SECRET` (kick.com → Settings → Developer) + a public URL (`ngrok http 8080`) set as the app's webhook: `https://<url>/api/webhooks/kick` |
| YouTube chat | `YOUTUBE_API_KEY` (Google Cloud → YouTube Data API v3); free quota ≈ 5 h of chat/day |
| Twitch clips | `TWITCH_CLIENT_ID`, `TWITCH_CLIENT_SECRET` (dev.twitch.tv/console, redirect URL `http://localhost:8080/api/twitch/callback`), then **Settings → Connect my Twitch account** |
| FFmpeg clips | FFmpeg on the PATH, or `FFMPEG_PATH`; put videos in the `videos/` folder |
| YouTube Shorts | `YOUTUBE_CLIENT_ID`, `YOUTUBE_CLIENT_SECRET` (Google Cloud → OAuth client ID, redirect `http://localhost:8080/api/publish/youtube/callback`) |
| TikTok drafts | `TIKTOK_CLIENT_KEY`, `TIKTOK_CLIENT_SECRET` — TikTok refuses `localhost`: only on a server with HTTPS |
| Forgotten password | `SMTP_HOST`, `SMTP_USER`, `SMTP_PASSWORD`, `MAIL_FROM` |
| Captions of the vertical clips | FFmpeg 8 or newer, and the speech model: run `.\scripts\get-caption-model.ps1` once (488 MB) |

The **Settings** page of the site shows what is set up.

**On a server:** `deploy/` (Docker Compose + Caddy for HTTPS). Step by step, in French: [docs/deploiement.md](docs/deploiement.md).
</details>

## API overview

| Method | Path | |
|---|---|---|
| `POST` | `/api/streams/from-url` | Register a stream from a Twitch / Kick / YouTube URL |
| `GET` `DELETE` | `/api/streams/{id}` | Read / delete a stream |
| `POST` `DELETE` `GET` | `/api/streams/{id}/monitoring` | Start / stop / status of chat monitoring |
| `GET` | `/api/streams/{id}/hype/live` | Live hype score (Server-Sent Events) |
| `GET` | `/api/streams/{id}/highlights` | Detected highlights |
| `PUT` `DELETE` | `/api/streams/{id}/recording` | Link your recording of the stream |
| `POST` | `/api/highlights/{id}/clip` | Cut a highlight from the recording (`202 Accepted`) |
| `GET` `POST` | `/api/clips` | List / create clips; `GET /api/clips/{id}/file` streams the MP4 |
| `GET` | `/api/twitch/login` | Connect a Twitch account (OAuth 2 authorization code flow) |
| `POST` | `/api/webhooks/kick` | Kick webhook (signature verified) |
| `PUT` | `/api/highlights/{id}/rating` | 👍 / 👎 (`{"good": true}`, `false` or `null`) |
| `GET` | `/api/streams/{id}/tuning` | The score this stream's moments need, learned from the ratings |
| `GET` `POST` | `/api/clips/{id}/publications` | Post the vertical clip to YouTube / TikTok (`202`), and follow it |
| `GET` | `/api/publish/{youtube\|tiktok}/login` | Connect an account to post to (OAuth 2) |
| `POST` | `/api/auth/forgot-password`, `/reset-password`, `/delete-account` | Account life |
| `GET` | `/api/integrations` | What is configured |

## Design notes

- **Hype is relative.** 50 messages per 5 s is calm for a 50k-viewer stream and an explosion for a small one, so the score
  compares each window to the stream's own recent average (messages *and* distinct chatters, so one spammer can't fake hype).
- **Clips are asynchronous.** `POST` answers `202 Accepted` immediately; a single worker thread runs FFmpeg so encodes
  never compete for the CPU; the UI polls until the clip is `READY`.
- **Highlight timing.** Chat reacts *after* the action (stream delay + reading + typing), so a highlight clip covers
  25 s before the detection to 5 s after.
- **Security.** Secrets only in `.env` (git-ignored); webhook signatures verified; OAuth `state` checked once (anti-CSRF);
  clip sources restricted to one folder (path traversal refused); FFmpeg arguments passed as a list (no shell injection).
- **Feature packages, decoupled by events.** `StreamDeletedEvent` and `HighlightDetectedEvent` let monitoring and Twitch
  clipping react without the stream or hype packages knowing about them.

## Responsible use

HYPECLUTCH only uses **official, public APIs** and reads chats the way a viewer does. FFmpeg clips are made **only from
videos you put in the `videos/` folder**. Use your own recordings or content you have the rights to. Twitch clips are
created through Twitch's own clip feature, which streamers can disable.

## Project structure

```
backend/   Spring Boot app — packages by feature: stream, chat (twitch, kick, youtube), hype, monitoring, clip, twitch
frontend/  Angular app — pages: overview, streams, stream dashboard, clips, settings (+ hidden /design-system style guide)
scripts/   start-dev.ps1, get-caption-model.ps1, explainer/ (makes the homepage video: node scripts/explainer/render.mjs)
deploy/    the server: compose.yml, Caddyfile, .env.example, backup.sh, update.sh
videos/    your recordings (git-ignored)        clips/  generated clips (git-ignored)
```
