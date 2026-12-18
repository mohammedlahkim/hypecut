# Accounts, free tries and paid plans — design

**Ask (user, 2026-12-18):** "go comptes et fais aussi un plan (15$ par mois 30$ 3mois 89.99$ par année en offre limitée) et 3 free tries du logiciel, des authentifications et tout fais ton truc". The user handed over every how-decision.

## Why
HYPECLUTCH is moving from a local single-user tool to a hosted product people pay for. That needs accounts (each user sees only their data), a free way to try it, and subscriptions.

## Decisions (Claude's calls, user delegated them)
- **Auth:** email + password (BCrypt), Spring Security server session (HttpOnly cookie, SameSite=Lax), CSRF with `csrf.spa()` (XSRF-TOKEN cookie, Angular sends X-XSRF-TOKEN automatically). The frontend reaches the API through the same origin (dev proxy), so no CORS. Password 8–128 chars, email lowercased. Login attempts limited: 10 failures per email per 15 min → 429.
- **Endpoints:** `POST /api/auth/signup`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me` (401 when logged out). Me = `{id, email, pro, plan, status, renewsAt, endsAt, freeTriesLeft, manageUrl}`.
- **Ownership:** `streams.owner_id` and `clips.owner_id` (FK users). Every user-facing endpoint checks the stream/clip belongs to the logged-in user; another user's id answers 404. Unique stream key becomes (owner, platform, type, external id). The multi-stream SSE feed only carries the user's own streams.
- **Existing data:** the first account ever created adopts every stream and clip with no owner.
- **Twitch connection:** per user (table keyed by user id). The old single connection is dropped by the migration: connect again once.
- **Free tries:** 3 per account. One try = starting the chat monitor of a stream ("Watch the chat") that is not already being watched. Without a plan and with 0 tries left → 402 Payment Required.
- **Plans:** MONTHLY $15 / month, QUARTERLY $30 / 3 months, YEARLY $89.99 / year shown as "Limited offer". Prices in USD.
- **Payments:** Lemon Squeezy (merchant of record: handles worldwide VAT). Checkout created through its API with the user id in custom data; webhook `POST /api/billing/webhook` (HMAC-SHA256 `X-Signature`) keeps the user's subscription status. Pro while status is active / on_trial / past_due, or cancelled until `ends_at`. Configured from `.env` (LEMONSQUEEZY_API_KEY, LEMONSQUEEZY_STORE_ID, LEMONSQUEEZY_WEBHOOK_SECRET, LEMONSQUEEZY_VARIANT_MONTHLY / _QUARTERLY / _YEARLY); unconfigured → checkout answers 503 "payments are not set up yet", the rest works.
- **Frontend:** `/login`, `/signup`, `/pricing` (public). `/app` requires a session (guard → /login?next=). 401 from the API → login page. Sidebar shows the account, "Pro" or "N free tries left", log out. Settings get an Account & plan card (manage subscription link). A 402 on "Watch the chat" sends to /pricing. Homepage gets Log in / Start free and a pricing section.

## Not in this change
Password reset and email verification (need an email sender), login with Twitch/Google, hosting, legal pages (terms, privacy).
