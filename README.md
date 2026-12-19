# JARVIS AI

A personal AI assistant for Android: Kotlin, Jetpack Compose, its own AI brain through our own Cloudflare Worker (Gemini free key or Claude, with own web search), an offline mini-brain on the phone, voice in Hindi / English / Hinglish, phone tools, WhatsApp drafts, YouTube sharing, encrypted storage and app lock.

Version: **1.2.0-beta** (debug APK built by GitHub Actions on every push to `main`).

See [`docs/UPGRADE-1.2.md`](docs/UPGRADE-1.2.md) for the Iron Man HUD, autonomous agent and Indian voice upgrade.

## Download (latest debug APK)
- Release page: https://github.com/clggamer53-byte/jarvis-ai/releases/tag/debug-latest
- Direct file: https://github.com/clggamer53-byte/jarvis-ai/releases/download/debug-latest/jarvis-ai-debug.apk
- Mirror: `https://gh-proxy.com/https://github.com/clggamer53-byte/jarvis-ai/releases/download/debug-latest/jarvis-ai-debug.apk`
- Mirror: `https://ghproxy.net/https://github.com/clggamer53-byte/jarvis-ai/releases/download/debug-latest/jarvis-ai-debug.apk`

## What works
- **AI Core (Iron Man HUD)**: rotating holographic rings around a glowing blue core, real-time waveform, listening/thinking/speaking animations, battery/link/voice/wake dashboard, task step panel, mic button, mute button (emergency mic shutdown), confirmation cards.
- **JARVIS personality**: calm, confident, lightly witty, calls you "Sir", replies in Hindi / English / Hinglish, understands intentions, keeps context, asks when unclear, plans multi-step tasks with tools and recovers from errors.
- **Chat**: real AI answers with streaming text, web search for fresh facts, saved in an encrypted file. Works with a free Gemini key or a Claude key. Basic commands also work offline with no key (offline brain).
- **Task History**: every request with its status.
- **Integrations**: live status for Claude, web search, voice, wake word, phone tools, contacts & calls, WhatsApp, media & YouTube.
- **Privacy**: view/delete memory, microphone mute (emergency shutdown), app lock (fingerprint/PIN), wake word toggle, audit log, delete all data.
- **Settings**: encrypted proxy URL + app token, test connection, language, Indian voice profiles (Indian Male default, Indian Female, Hinglish, Hindi), speaking speed, pitch, volume, voice preview, continuous conversation.
- **Voice**: tap-to-talk, natural Indian voice (ElevenLabs Indian voices through the Worker, streamed sentence by sentence; phone TTS Indian English/Hindi fallback), speak while listening / interrupt by tapping the mic, opt-in **"Hey Jarvis"** wake word that answers "Ji Sir, boliye" and runs one command with the app closed.
- **Tools**: battery, date/time, open apps/websites/settings/camera, torch, volume, alarm, timer, reminder, contacts, call (confirm), dialer, WhatsApp draft (confirm), WhatsApp media share (confirm), media search, YouTube share (confirm), YouTube search, memory.

## Setup (one time)
1. Get a free Gemini API key at https://aistudio.google.com/apikey (or use a Claude key).
2. Save project secrets: `GEMINI_API_KEY`, `CLOUDFLARE_API_TOKEN`, `CLOUDFLARE_ACCOUNT_ID`, `APP_TOKEN`, `ELEVENLABS_API_KEY` (for the Indian voice), and optionally `ANTHROPIC_API_KEY`, `TAVILY_API_KEY`.
3. Deploy the Worker:
   ```bash
   cd backend/claude-proxy
   npm install
   npx wrangler deploy
   npx wrangler secret put APP_TOKEN
   npx wrangler secret put GEMINI_API_KEY
   npx wrangler secret put ELEVENLABS_API_KEY
   ```
4. In the app: Settings → AI connection → paste Worker URL + `APP_TOKEN` → Save → Test connection.
5. Privacy → Wake word "Hey Jarvis" → ON → allow microphone.
6. Settings → VOICE — INDIAN → pick a profile and tap **Preview voice**.

See `docs/OWN-AI.md` for the own AI brain and web search, `docs/UPGRADE-1.2.md` for the 1.2 upgrade (HUD, agent, Indian voice, limits), `docs/PHASE-4-9.md` for the full guide and limits, and `docs/PHASE-1-ARCHITECTURE.md` for the design.

## Build locally
```bash
./gradlew assembleDebug --no-daemon --console=plain
```
Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
