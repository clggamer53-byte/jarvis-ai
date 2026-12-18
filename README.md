# JARVIS AI

A personal AI assistant for Android: Kotlin, Jetpack Compose, Claude API through our own Cloudflare Worker, voice in Hindi / English / Hinglish, phone tools, WhatsApp drafts, YouTube sharing, encrypted storage and app lock.

Version: **1.0.0-beta** (debug APK built by GitHub Actions on every push to `main`).

## Download (latest debug APK)
- Release page: https://github.com/clggamer53-byte/jarvis-ai/releases/tag/debug-latest
- Direct file: https://github.com/clggamer53-byte/jarvis-ai/releases/download/debug-latest/jarvis-ai-debug.apk
- Mirror: `https://gh-proxy.com/https://github.com/clggamer53-byte/jarvis-ai/releases/download/debug-latest/jarvis-ai-debug.apk`
- Mirror: `https://ghproxy.net/https://github.com/clggamer53-byte/jarvis-ai/releases/download/debug-latest/jarvis-ai-debug.apk`

## What works
- **AI Core**: glowing orb, waveform from the real microphone, mic button, live answer text, confirmation cards.
- **Chat**: real Claude answers with streaming text, web search for fresh facts, saved in an encrypted file.
- **Task History**: every request with its status.
- **Integrations**: live status for Claude, web search, voice, wake word, phone tools, contacts & calls, WhatsApp, media & YouTube.
- **Privacy**: view/delete memory, app lock (fingerprint/PIN), wake word toggle, audit log, delete all data.
- **Settings**: encrypted proxy URL + app token, test connection, language, voice options.
- **Voice**: tap-to-talk, spoken replies (natural ElevenLabs voice through the proxy, phone TTS fallback), opt-in **"Hey Jarvis"** wake word that answers "Yes sir, boliye" and runs one command with the app closed.
- **Tools**: battery, date/time, open apps/websites/settings/camera, torch, volume, alarm, timer, reminder, contacts, call (confirm), dialer, WhatsApp draft (confirm), WhatsApp media share (confirm), media search, YouTube share (confirm), YouTube search, memory.

## Setup (one time)
1. Save project secrets: `ANTHROPIC_API_KEY`, `CLOUDFLARE_API_TOKEN`, `CLOUDFLARE_ACCOUNT_ID`, `APP_TOKEN`, and optionally `ELEVENLABS_API_KEY`.
2. Deploy the Worker:
   ```bash
   cd backend/claude-proxy
   npm install
   npx wrangler deploy
   npx wrangler secret put ANTHROPIC_API_KEY
   npx wrangler secret put APP_TOKEN
   npx wrangler secret put ELEVENLABS_API_KEY   # optional
   ```
3. In the app: Settings → Claude connection → paste Worker URL + `APP_TOKEN` → Save → Test connection.
4. Privacy → Wake word "Hey Jarvis" → ON → allow microphone.

See `docs/PHASE-4-9.md` for the full guide and limits, and `docs/PHASE-1-ARCHITECTURE.md` for the design.

## Build locally
```bash
./gradlew assembleDebug --no-daemon --console=plain
```
Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
