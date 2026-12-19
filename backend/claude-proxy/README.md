# JARVIS AI — own AI proxy (Cloudflare Worker)

This Worker is JARVIS's brain. It keeps every AI key off the phone, gives the
brain web search, and speaks the same protocol to the app no matter which AI
provider is behind it.

| File | Purpose |
|---|---|
| `src/index.ts` | Routes: `/health`, `/v1/chat`, `/v1/tts`. App token check and daily limit. Never logs message content. |
| `src/env.ts` | Env types, allowed phone tools, provider pick (`AI_PROVIDER`), limits. |
| `src/gemini.ts` | Own Gemini brain (Google AI Studio key, free tier works). Translates the app protocol to Gemini streaming and runs the `web_search` tool on the Worker. |
| `src/anthropic.ts` | Claude brain (Anthropic key). Adds Claude's built-in web search. |
| `src/search.ts` | Web search: Tavily → Brave → built-in keyless search (live weather via Open-Meteo, DuckDuckGo instant answers, Wikipedia, Google News RSS). |
| `src/voices.ts` | Indian voice presets for `/v1/tts` (`indian_male` default, `indian_female`, `hinglish`, `hindi`) and their ElevenLabs voice IDs. |
| `wrangler.toml` | Cloudflare settings and vars (`AI_PROVIDER`, `GEMINI_MODEL`, `CLAUDE_MODEL`, `MAX_TOKENS`, `DAILY_LIMIT`, `WEB_SEARCH_MAX_USES`). |

## Routes
- `GET /health` → `{ok, provider, model, webSearch, searchEngine, tts, voices, voiceModel}` (needs `x-app-token`)
- `POST /v1/chat` → body `{system, messages, tools}` → Server-Sent Events stream (same format for Gemini and Claude)
- `POST /v1/tts` → body `{text, preset, speed}` → `audio/mpeg` streamed from ElevenLabs (Indian voices, `eleven_multilingual_v2`), or 501 when not configured. If a shared-library voice is rejected, it retries once with a premade voice.

## Which brain is used?
`AI_PROVIDER` in `wrangler.toml`:
- `auto` (default): Gemini if `GEMINI_API_KEY` is set, otherwise Claude.
- `gemini` (also `own` / `jarvis`): always Gemini.
- `anthropic`: always Claude.

## Secrets (set on Cloudflare, never written into this folder or the APK)
- `APP_TOKEN` — long random token the phone sends (required)
- `GEMINI_API_KEY` — free key from https://aistudio.google.com/apikey (recommended)
- `ANTHROPIC_API_KEY` — your Anthropic key (optional, paid)
- `TAVILY_API_KEY` — optional, better web search (free tier at https://tavily.com)
- `BRAVE_SEARCH_API_KEY` — optional, alternative web search
- `ELEVENLABS_API_KEY` — enables the Indian natural voice (optional)

Optional vars for custom voices (defaults are built-in Indian voices): `ELEVENLABS_VOICE_INDIAN_MALE`, `ELEVENLABS_VOICE_INDIAN_FEMALE`, `ELEVENLABS_VOICE_HINGLISH`, `ELEVENLABS_VOICE_HINDI`, `ELEVENLABS_MODEL_ID`.

## Deploy
```bash
cd backend/claude-proxy
npm install
npx wrangler deploy
npx wrangler secret put APP_TOKEN
npx wrangler secret put GEMINI_API_KEY
```

Copy the printed `*.workers.dev` URL and the `APP_TOKEN` into JARVIS AI → Settings → AI connection → Save → Test connection.

## Web search without any search key
With no Tavily or Brave key, the Worker's built-in search runs:
live weather (Open-Meteo), DuckDuckGo instant answers, Wikipedia, and Google
News RSS (latest news). Gemini's own Google Search grounding is not used
because Google does not offer it on the free tier.
