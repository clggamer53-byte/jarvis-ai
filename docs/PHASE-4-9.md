# JARVIS AI — Phases 4 to 9: Brain, Voice, Tools, WhatsApp, Media, Privacy

Status: code written and debug APK builds. Needs your Cloudflare Worker secrets and a real phone test.

---

## What is now inside the app (version 1.0.0-beta)

### Phase 4 — Claude brain + web search
- `backend/claude-proxy/` is a Cloudflare Worker. It holds `ANTHROPIC_API_KEY` and `APP_TOKEN`. The phone never has the Anthropic key.
- The Worker always adds Claude's built-in **web search** tool (`web_search_20250305`, up to 5 searches per request), so JARVIS can answer news, weather, prices, sports and anything fresh.
- `ClaudeProxyClient` (OkHttp + SSE) streams the answer to the screen as it arrives.
- `AssistantEngine` runs the agent loop: Claude asks a tool → app runs it → result goes back → up to 6 rounds.
- Risky tools stop at the **confirmation gate** (`ConfirmCard`). Nothing runs without your tap.

### Phase 5 — Voice
- Mic button and the mic in Chat use Android `SpeechRecognizer` (`en-IN` for Auto/English, `hi-IN` for Hindi). The orb and waveform react to the real microphone level.
- Spoken replies: natural **ElevenLabs** voice through the Worker (`/v1/tts`) when `ELEVENLABS_API_KEY` is set; otherwise the phone's Google TTS voice (best Hindi/English voice picked automatically).
- **Wake word "Hey Jarvis"** (opt-in): a foreground service with a permanent notification listens only while switched on. It hears "Jarvis" → says "Yes sir, boliye" → listens for one command → runs it → speaks the answer. Works with the app closed. No audio is saved.
- If a command needs confirmation (call, WhatsApp, share), the app is brought forward and the card waits for your tap.

### Phase 6 — Phone tools
| Tool | What it does |
|---|---|
| `battery_status` | Battery % and charging |
| `get_datetime` | Date, day, time |
| `open_app` | Opens installed apps by name |
| `open_website` | Opens http/https links |
| `open_settings` | Wi-Fi, Bluetooth, location, sound, etc. |
| `open_camera` | Opens camera app |
| `torch` | Torch on/off |
| `set_volume` | Media volume 0–100 |
| `set_alarm`, `set_timer` | Alarm / timer screen with values filled |
| `create_reminder` | Notification reminder after N minutes |
| `find_contact` | Contact lookup (READ_CONTACTS) |
| `make_call` | **Confirm** → direct call (CALL_PHONE) or dialer fallback |
| `open_dialer` | Dialer with number |
| `remember_fact`, `recall_memory`, `forget_fact` | Encrypted memory |

### Phase 7 — WhatsApp (official draft only)
- `prepare_whatsapp_message`: **Confirm** card shows contact + exact text → opens `wa.me` chat with the draft. You tap Send in WhatsApp.
- `share_to_whatsapp`: shares a photo/video by name through the official Android share sheet.

### Phase 8 — Media & YouTube
- `search_media`: lists matching photos, videos, songs (needs media permission).
- `share_to_youtube`: **Confirm** → sends the video to the YouTube app with your prepared title/description. You finish the upload in YouTube.
- `play_on_youtube`: opens YouTube search.
- Direct YouTube Data API upload (OAuth) is **not** included — it needs your Google Cloud OAuth setup. The share-to-YouTube path does the same job with zero setup.

### Phase 9 — Privacy & security
- All local data (chat, tasks, memory facts, audit log) is in one **AES-256-GCM encrypted file**; the key is in the Android **Keystore** hardware.
- Proxy URL + app token are stored in a separate encrypted file.
- **App lock**: fingerprint / face / device PIN (`BiometricPrompt`). When on, screenshots and recent-apps preview are hidden (`FLAG_SECURE`).
- Privacy screen: view/delete memory, audit log, clear tasks, delete all data (rotates the key), and a live list of what JARVIS never does.

---

## One-time setup

### 1. Claude API key + Cloudflare account
1. Create an Anthropic API key at https://console.anthropic.com (billing/credit needed).
2. Create a free Cloudflare account.
3. Save these as Freebuff project secrets (Settings → Project settings → Secrets):
   - `ANTHROPIC_API_KEY`
   - `CLOUDFLARE_API_TOKEN` (Cloudflare dashboard → My Profile → API Tokens → Edit Cloudflare Workers template)
   - `CLOUDFLARE_ACCOUNT_ID` (Cloudflare dashboard → Workers & Pages → right side)
   - `APP_TOKEN` (any long random string, 32+ characters)
   - `ELEVENLABS_API_KEY` (optional, for natural human-like voice)

### 2. Deploy the Worker
```bash
cd backend/claude-proxy
npm install
npx wrangler deploy
```
Or from the repo root with secrets already exported as env vars, set the Worker secrets on Cloudflare:
```bash
npx wrangler secret put ANTHROPIC_API_KEY
npx wrangler secret put APP_TOKEN
npx wrangler secret put ELEVENLABS_API_KEY   # optional
```
The deploy prints a URL like `https://jarvis-claude-proxy.<name>.workers.dev`.

### 3. Connect the app
1. JARVIS AI → Settings → **Claude connection**: paste the Worker URL and the same `APP_TOKEN`.
2. Tap **Save**, then **Test connection**. It should say `Connected. claude-sonnet-5-5 · Natural voice ready` (or "Natural voice off").
3. Allow permissions when the app asks (microphone, contacts, phone, media, notifications). Each is requested one at a time at first use.

### 4. Turn on wake word
Privacy → **Wake word "Hey Jarvis"** → ON → allow microphone (and notifications on Android 13+).
A permanent notification "JARVIS is ready" shows while it listens. Say **"Hey Jarvis"** → **"Yes sir, boliye"** → your command.

---

## Limits to know
- **Wake word** needs the microphone continuously, so battery use is higher. It is off by default and can be switched off any time. Android shows a permanent notification; that is required by Android for a microphone foreground service.
- **Speech recognition** uses the phone's Google speech service; Hinglish works best with Auto/English (`en-IN`).
- **Natural voice** (ElevenLabs) is optional and paid per character on ElevenLabs; without the key the phone voice is used.
- **WhatsApp** never auto-sends. Calls, shares and YouTube uploads always show a Confirm card.
- **Direct YouTube upload** (Data API + OAuth) is not built; share-to-YouTube app is used instead.
- **Model names** come from `wrangler.toml` vars (`CLAUDE_MODEL` default `claude-sonnet-5-5`); change there if your Anthropic account uses a different model.
