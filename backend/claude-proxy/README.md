# JARVIS AI — Claude proxy (Cloudflare Worker)

This folder holds the small server that keeps the Anthropic API key off the phone.

Status: **placeholder created in Phase 2. The Worker code is written in Phase 4.**

What will live here in Phase 4:

| File | Purpose |
|---|---|
| `src/index.ts` | The Worker. Checks the app token, applies a rate limit, forwards chat requests to the Anthropic Messages API with streaming, and never logs message content. |
| `wrangler.toml` | Cloudflare settings (already created). |
| `package.json` | Dev tools for deploying (`wrangler`). |

Secrets (set on Cloudflare, never written into this folder):

- `ANTHROPIC_API_KEY` — your Anthropic key.
- `APP_TOKEN` — a long random token that the phone must send.

No commands are needed here until Phase 4.
