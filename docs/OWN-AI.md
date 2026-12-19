# JARVIS AI — Apna AI brain (own AI + web search + offline brain)

Version 1.1.0-beta. The app no longer depends on one company's AI. JARVIS now has its **own brain** inside the Cloudflare Worker (`backend/claude-proxy`), with its own web search, and a small **offline brain** on the phone.

## 1. Three layers of JARVIS

| Layer | Where | Needs internet? | Needs a key? | What it does |
|---|---|---|---|---|
| **Offline brain** (`LocalBrain.kt`) | Phone | No | No | Simple fixed commands: time, date, battery, torch, volume, open app / website, camera, settings, alarm, timer, reminder, remember / recall memory, small talk. |
| **Own AI brain** (`src/gemini.ts`) | Worker | Yes | `GEMINI_API_KEY` (**free** from Google AI Studio) | Real answers to any question, smooth conversation, web search, all 22 phone tools. |
| **Claude brain** (`src/anthropic.ts`) | Worker | Yes | `ANTHROPIC_API_KEY` (paid) | Same, through Claude. Optional. |

`AI_PROVIDER` in `wrangler.toml` chooses: `auto` (Gemini if its key exists, else Claude), `gemini` (also `own` / `jarvis`), or `anthropic`.

If the Worker is not connected (or there is no internet), the app falls back to the offline brain for simple commands. Other questions get a clear error, not a wrong answer.

## 2. Own web search (`src/search.ts`)

The Worker gives the AI brain a `web_search` tool. When the AI asks for it, the Worker searches and feeds the results back, inside the same answer. Engines, in order:

1. **Tavily** — if `TAVILY_API_KEY` is set (optional, free tier at https://tavily.com).
2. **Brave Search** — if `BRAVE_SEARCH_API_KEY` is set (optional).
3. **Built-in keyless search** (works with no extra key):
   - Live weather from Open-Meteo (temperature, feels like, humidity, wind, today min/max).
   - DuckDuckGo instant answers (Wikipedia-style facts).
   - Wikipedia search + summary.
   - Google News RSS (India edition) for latest news.

Note: Gemini's own "Google Search grounding" is **not** used, because Google does not include it in the free tier. Claude's built-in web search is still added when Claude is the brain.

## 3. What the user has to do (one time, free)

1. Get a free Gemini API key: https://aistudio.google.com/apikey → "Create API key" → copy.
2. Free Cloudflare account → API token (Edit Cloudflare Workers template) + Account ID.
3. Save as Freebuff project secrets (Settings → Project settings → Secrets):
   - `GEMINI_API_KEY` (free, recommended)
   - `CLOUDFLARE_API_TOKEN`
   - `CLOUDFLARE_ACCOUNT_ID`
   - `APP_TOKEN` (any long random text, 32+ characters)
   - optional: `ANTHROPIC_API_KEY`, `ELEVENLABS_API_KEY`, `TAVILY_API_KEY`
4. Deploy the Worker (`npx wrangler deploy`).
5. In the app: Settings → **AI connection** → Worker URL + `APP_TOKEN` → Save → Test connection. It shows: `Connected. Gemini · gemini-3.8-flash · Web search: builtin · Natural voice …`.

## 4. Honest limits

- A full AI model (like ChatGPT or Gemini itself) cannot be written from scratch here. "Apna AI" here means: your own brain service (Worker) with your own key, your own web search, your own phone tools, your own memory, and your own offline mini-brain. Free tier means Google may use free-tier prompts to improve its products; use a paid key or Claude if that is not acceptable.
- Free Gemini keys have per-minute and per-day limits. On a limit hit the app shows the error; try again in a minute.
- Changing the model: edit `GEMINI_MODEL` in `wrangler.toml` (for example `gemini-3.8-flash`, `gemini-3.6-flash`, `gemini-4-hydrogen`) and deploy again.
- The offline brain understands fixed commands. It does not answer open questions.

## 5. Files

- Worker: `backend/claude-proxy/src/{index,env,gemini,anthropic,search}.ts`, `wrangler.toml`, `README.md`.
- App: `app/src/main/java/com/jarvis/ai/domain/engine/LocalBrain.kt`, small changes in `AssistantEngine.kt`, `AssistantController.kt`, `SettingsScreen.kt`, `app/build.gradle.kts` (versionCode 5, versionName 1.1.0-beta).
