# JARVIS AI — Claude proxy (Cloudflare Worker)

This Worker keeps the Anthropic API key off the phone.

| File | Purpose |
|---|---|
| `src/index.ts` | Worker code. Checks the app token, applies a daily limit, forwards chat to Claude with streaming, adds Claude's web search tool, and optionally serves ElevenLabs voice. Never logs message content. |
| `wrangler.toml` | Cloudflare settings and non-secret vars (`CLAUDE_MODEL`, `MAX_TOKENS`, `DAILY_LIMIT`, `WEB_SEARCH_MAX_USES`). |
| `package.json` | `wrangler` dev tool. |

## Routes
- `GET /health` → `{ok, model, webSearch, tts}` (needs `x-app-token`)
- `POST /v1/chat` → body `{system, messages, tools}` → Anthropic Messages API stream (SSE)
- `POST /v1/tts` → body `{text}` → `audio/mpeg` from ElevenLabs, or 501 when not configured

## Secrets (set on Cloudflare, never written into this folder or the APK)
- `ANTHROPIC_API_KEY` — your Anthropic key (required)
- `APP_TOKEN` — long random token the phone sends (required)
- `ELEVENLABS_API_KEY` — enables the natural human-like voice (optional)

## Deploy
```bash
cd backend/claude-proxy
npm install
npx wrangler deploy
npx wrangler secret put ANTHROPIC_API_KEY
npx wrangler secret put APP_TOKEN
npx wrangler secret put ELEVENLABS_API_KEY   # optional
```
Copy the printed `*.workers.dev` URL and the `APP_TOKEN` into JARVIS AI → Settings → Claude connection → Save → Test connection.
