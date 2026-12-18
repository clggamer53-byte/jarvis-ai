# JARVIS AI — Phase 1: Architecture and Build Plan

Status: Phase 1 deliverable. No app code is written yet.
Date: 18 December 2026

---

## 1. What we are building (in simple words)

JARVIS AI is a personal assistant that lives on your Android phone.

You speak or type a request, for example:

- "Papa ko call karo"
- "WhatsApp par Priya ko bolo kal 5 baje milte hain"
- "Find the birthday video and share it on WhatsApp"
- "Make a YouTube title and description for this video"
- "Set an alarm for 6:30 AM"
- "Kitni battery hai?"

The app understands the request, plans the steps, asks for your permission where needed, uses official Android features to do the work, and tells you honestly what happened.

It is not a chatbot. It is an agent: an app that can use tools on your phone.

---

## 2. The big picture

```
┌──────────────────────────────────────────────────────────────┐
│                    ANDROID PHONE (the app)                   │
│                                                              │
│  ┌───────────────┐   voice    ┌──────────────────────────┐   │
│  │ Mic button /  │───────────▶│  Speech recognition      │   │
│  │ wake word     │            │  (Android SpeechRecognizer│   │
│  └───────────────┘            └────────────┬─────────────┘   │
│                                            │ text            │
│  ┌───────────────┐   text     ┌────────────▼─────────────┐   │
│  │ Chat / Core UI│───────────▶│      Assistant Engine    │   │
│  │ (Jetpack      │◀───────────│  (plans, runs tools,     │   │
│  │  Compose)     │  speech    │   confirms, remembers)   │   │
│  └───────────────┘◀───────────└──────┬──────────┬────────┘   │
│                         TTS           │          │            │
│                                       │          │ HTTPS      │
│                        ┌──────────────▼──┐   ┌───▼─────────┐  │
│                        │  Tools (phone)  │   │ Claude API  │  │
│                        │  calls, WhatsApp│   │ client      │  │
│                        │  files, alarms  │   └───┬─────────┘  │
│                        │  YouTube, memory│       │            │
│                        └────────┬────────┘       │            │
│                                 │                │            │
│                        ┌────────▼────────┐       │            │
│                        │ Encrypted local │       │            │
│                        │ storage + lock  │       │            │
│                        └─────────────────┘       │            │
└──────────────────────────────────────────────────┼───────────┘
                                                   │
                        ┌──────────────────────────▼───────────┐
                        │  CLOUDFLARE WORKER (our proxy)       │
                        │  • holds the Claude API key (secret) │
                        │  • checks app token, rate limits     │
                        │  • forwards chat + tool definitions  │
                        └──────────────────┬───────────────────┘
                                           │
                        ┌──────────────────▼───────────────────┐
                        │  ANTHROPIC CLAUDE API                │
                        │  (the AI brain)                      │
                        └──────────────────────────────────────┘
```

Two rules sit above every part of this design:

1. **The API key never goes in the APK.** The phone talks to our small proxy. The proxy holds the key.
2. **The phone performs actions, not the AI.** Claude only *requests* a tool. The app checks the request, asks you to confirm when needed, runs the tool, and sends the real result back.

---

## 3. Technology choices

| Part | Choice | Why |
|---|---|---|
| Language | Kotlin | Standard for Android. |
| UI | Jetpack Compose + Material 3 | Modern screens, easy animation for the core. |
| Architecture | MVVM + clean layers, one app module | Simple to learn, easy to keep working. |
| AI | Claude API (Anthropic), via backend proxy | Strong tool use, Hindi/English/Hinglish, long context. Default model: Claude Sonnet 5.5 (`claude-sonnet-5-5`), configurable on the proxy. Fast/cheap option: Claude Haiku 5.5 (`claude-haiku-5-5`). |
| Proxy | Cloudflare Worker (TypeScript), free tier | No server to manage. Secrets stay on Cloudflare. Cheap and fast. |
| Speech to text | Android `SpeechRecognizer` | Built into Android. Supports `en-IN` (good for Hinglish) and `hi-IN`. |
| Text to speech | Android `TextToSpeech` | Built into Android. Hindi and Indian English voices. |
| Wake word | Optional: Picovoice Porcupine (runs on the phone) | Android has no official always-on wake-word API for third-party apps. |
| Networking | OkHttp + kotlinx.serialization | Small, well tested, supports streaming. |
| Local database | Room + SQLCipher (encrypted) | Chat, memory, and task history stay encrypted at rest. |
| Secrets on phone | Android Keystore + EncryptedSharedPreferences | Keys never leave the secure hardware. |
| App lock | `BiometricPrompt` | Fingerprint or face to open the app. |
| Dependencies | Hilt | Standard dependency injection. |
| YouTube | YouTube Data API v3 + OAuth 2.0 (AppAuth, PKCE) | Official upload API. Plus "share to YouTube app" as a simple path. |
| Firebase | **Not used in v1** | Not needed. Messages go through our proxy. Can add Firebase App Check later to stop proxy abuse. |

Minimum Android version: Android 8.0 (API 26). Target: current Android (API 36).

---

## 4. App structure (where every file will go)

```
JarvisAI/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/libs.versions.toml          ← all library versions in one place
├── gradlew, gradlew.bat, gradle/wrapper/
├── keystore/                          ← NOT in git; release signing key
├── docs/                              ← these documents
│   └── PHASE-1-ARCHITECTURE.md
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml    ← permissions, services, providers
        │   ├── res/                   ← icons, strings, themes
        │   └── java/com/jarvis/ai/
        │       ├── JarvisApp.kt               ← app start, DI setup
        │       ├── MainActivity.kt            ← single screen host + biometric lock
        │       │
        │       ├── core/                      ← shared, no business logic
        │       │   ├── ui/theme/              ← black + blue JARVIS theme
        │       │   ├── ui/components/         ← glowing orb, waveform, cards, buttons
        │       │   ├── util/                  ← text, time, language helpers
        │       │   └── PermissionHelper.kt    ← asks for one permission at a time
        │       │
        │       ├── data/
        │       │   ├── remote/
        │       │   │   ├── ClaudeProxyClient.kt   ← calls our Worker, reads stream
        │       │   │   ├── ClaudeDtos.kt          ← request/response data classes
        │       │   │   └── SseParser.kt           ← reads server-sent events
        │       │   ├── local/
        │       │   │   ├── JarvisDatabase.kt      ← encrypted Room database
        │       │   │   ├── ChatDao.kt, TaskDao.kt, MemoryDao.kt
        │       │   │   └── entities/              ← ChatMessageEntity, TaskEntity, MemoryEntity
        │       │   └── secure/
        │       │       ├── KeystoreManager.kt     ← creates/uses hardware keys
        │       │       ├── SecureStore.kt         ← encrypted settings and tokens
        │       │       └── DatabaseKeyProvider.kt ← random DB passphrase, wrapped by Keystore
        │       │
        │       ├── domain/
        │       │   ├── model/                 ← ChatMessage, ToolCall, ToolResult, TaskRecord, MemoryItem...
        │       │   ├── engine/
        │       │   │   ├── AssistantEngine.kt     ← the agent loop (the heart of the app)
        │       │   │   ├── SystemPrompt.kt        ← rules for Claude (language, honesty, tools)
        │       │   │   ├── ConversationTrimmer.kt ← keeps context inside a token budget
        │       │   │   ├── Tool.kt                ← interface every tool implements
        │       │   │   ├── ToolRegistry.kt        ← list of tools + JSON schemas
        │       │   │   └── ConfirmationGate.kt    ← pauses risky tools until the user taps Confirm
        │       │   └── tools/
        │       │       ├── contact/FindContactTool.kt
        │       │       ├── whatsapp/PrepareWhatsAppMessageTool.kt
        │       │       ├── whatsapp/ShareToWhatsAppTool.kt
        │       │       ├── phone/MakeCallTool.kt
        │       │       ├── phone/OpenDialerTool.kt
        │       │       ├── files/SearchMediaTool.kt
        │       │       ├── files/GetMediaDetailsTool.kt
        │       │       ├── youtube/PrepareYouTubeMetadataTool.kt
        │       │       ├── youtube/ShareToYouTubeAppTool.kt
        │       │       ├── youtube/UploadToYouTubeTool.kt
        │       │       ├── device/OpenAppTool.kt
        │       │       ├── device/SetAlarmTool.kt
        │       │       ├── device/CreateReminderTool.kt
        │       │       ├── device/BatteryStatusTool.kt
        │       │       ├── device/OpenCameraTool.kt
        │       │       ├── device/OpenWebsiteTool.kt
        │       │       ├── device/OpenSettingsTool.kt
        │       │       └── memory/RememberTool.kt, RecallTool.kt, ForgetTool.kt
        │       │
        │       ├── platform/                  ← thin wrappers over Android APIs
        │       │   ├── ContactsRepository.kt
        │       │   ├── TelephonyLauncher.kt
        │       │   ├── WhatsAppLauncher.kt
        │       │   ├── MediaStoreRepository.kt
        │       │   ├── FileSharer.kt           ← FileProvider + ACTION_SEND
        │       │   ├── AppLauncher.kt
        │       │   ├── AlarmLauncher.kt
        │       │   ├── ReminderScheduler.kt + ReminderReceiver.kt
        │       │   ├── BatteryReader.kt
        │       │   ├── CameraLauncher.kt
        │       │   ├── WebLauncher.kt
        │       │   ├── SettingsLauncher.kt
        │       │   └── youtube/YouTubeAuthManager.kt, YouTubeUploader.kt
        │       │
        │       ├── voice/
        │       │   ├── speech/SpeechRecognizerManager.kt  ← listen, partial text, levels
        │       │   ├── tts/TtsManager.kt                  ← speak, pick Hindi/English voice
        │       │   ├── wake/WakeWordService.kt            ← foreground service (opt-in)
        │       │   └── wake/WakeWordDetector.kt           ← interface + Porcupine implementation
        │       │
        │       ├── features/
        │       │   ├── splash/SplashScreen.kt                       ← black JARVIS AI splash (Phase 2)
        │       │   ├── core/JarvisCoreScreen.kt + CoreViewModel.kt   ← orb, waveform, mic
        │       │   ├── chat/ChatScreen.kt + ChatViewModel.kt
        │       │   ├── history/HistoryScreen.kt + HistoryViewModel.kt
        │       │   ├── privacy/PrivacyScreen.kt + PrivacyViewModel.kt ← memory viewer, permissions, wipe
        │       │   ├── integrations/IntegrationsScreen.kt             ← WhatsApp, Calls, YouTube, etc.
        │       │   └── settings/SettingsScreen.kt                     ← wake word, voice, language, proxy URL
        │       │
        │       └── di/AppModule.kt, NetworkModule.kt, DatabaseModule.kt
        │
        ├── test/                         ← unit tests (engine, tool JSON, SSE parser)
        └── androidTest/                  ← optional device tests
└── backend/
    └── claude-proxy/
        ├── src/index.ts                 ← Worker: auth check, rate limit, forward to Anthropic
        ├── wrangler.toml                ← Cloudflare config
        └── README.md                    ← deploy commands (Phase 4)
```

Plain-language guide:

- **`features/`** = what you see on screen.
- **`domain/engine/`** = the thinking loop. It decides what to do next.
- **`domain/tools/` + `platform/`** = the hands. Each tool does one phone action.
- **`data/`** = the memory. Encrypted database and secure storage.
- **`voice/`** = ears and mouth.
- **`backend/`** = the proxy that keeps the API key safe.

---

## 5. How one request flows (the agent loop)

Example: "Papa ko WhatsApp par bolo main late aaunga"

1. You tap the mic (or say "Jarvis"). Speech recognition turns your voice into text. The app shows a clear "Listening…" indicator.
2. `AssistantEngine` saves the message in the encrypted database.
3. It builds the Claude request:
   - System prompt (rules + language + honesty rules)
   - Last N messages (trimmed to fit the context budget)
   - Stored memory facts that are on and relevant
   - Tool list (only tools whose integration is enabled and permitted)
4. The request goes to the Cloudflare Worker. The Worker adds the API key and calls the Claude Messages API with `stream: true`.
5. Claude answers with a `tool_use` request: `find_contact { "name": "Papa" }`.
6. The app runs `find_contact` (read-only, no confirmation needed). Result: one contact, "Papa", +91 98xxxxxx.
7. The app sends the tool result back to Claude.
8. Claude answers with `prepare_whatsapp_message { "phone": "+91…", "message": "Main late aaunga" }`.
9. **ConfirmationGate stops here.** The app shows a card: recipient name and number, exact message text, and the buttons **Cancel** and **Open WhatsApp**. Nothing is sent by the model.
10. You tap **Open WhatsApp**. The app opens the official WhatsApp chat with the text pre-filled (via `https://wa.me/<number>?text=...`). You tap Send in WhatsApp.
11. The tool result says: "WhatsApp opened with the draft. The user must tap Send. Delivery is not confirmed by the app."
12. Claude tells you in your language: "WhatsApp khol diya hai. Message draft ho gaya hai — bas Send dabaiye."
13. `AssistantEngine` saves a task record: what was asked, each step, the result (`opened_draft`, not `sent`), and time. The app speaks the reply with TTS while showing it in the chat.

Key rule: **the model can only claim what a tool actually reported.** If a tool fails, the tool result says so, and the model must tell you it failed. The app never shows "Done" unless a tool result confirms it.

Multi-step tasks work the same way. For "find the birthday video, write a YouTube title, and share it to WhatsApp", Claude calls tools one by one: `search_media` → `get_media_details` (if needed) → `prepare_youtube_metadata` → `share…` with a confirmation before each risky step. The loop stops after a maximum of 6 tool rounds to avoid runaway loops.

---

## 6. Tool catalogue

Each tool has a name, a description, a JSON input schema, a risk level, and a permission need.

| Tool | Android API used | Permission | Confirmation? |
|---|---|---|---|
| `find_contact` | Contacts Provider | `READ_CONTACTS` | No (read-only) |
| `prepare_whatsapp_message` | `https://wa.me/<number>?text=...` Intent | None | **Yes** (shows number + text) |
| `share_to_whatsapp` | `ACTION_SEND` / `ACTION_SEND_MULTIPLE` with `FileProvider` URI | Media read access (or Photo Picker) | **Yes** (shows files + caption) |
| `make_call` | `ACTION_CALL` (falls back to `ACTION_DIAL`) | `CALL_PHONE` | **Yes** (shows name + number) |
| `open_dialer` | `ACTION_DIAL` | None | No |
| `search_media` | `MediaStore` query by type/name/date; or system Photo Picker | `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` (13+), `READ_EXTERNAL_STORAGE` (≤12), or none with picker | No (returns list only) |
| `get_media_details` | `MediaStore` metadata (name, size, duration, date) | same as above | No |
| `prepare_youtube_metadata` | Claude generates title, description, tags | None | No |
| `share_to_youtube_app` | `ACTION_SEND` with video MIME → YouTube app / share sheet | File read via `FileProvider` | **Yes** |
| `upload_to_youtube` | YouTube Data API v3 `videos.insert` (resumable) | Google OAuth `youtube.upload`; user consent | **Yes** (shows title, privacy, file size) |
| `open_app` | Package manager launch intent; `<queries>` in manifest | None | No |
| `set_alarm` | `AlarmClock.ACTION_SET_ALARM` | None (`SET_ALARM` optional) | No |
| `create_reminder` | `AlarmManager` + notification, or Calendar provider with a reminder | `POST_NOTIFICATIONS`, exact-alarm access on Android 12+ (fallback: inexact) | No |
| `battery_status` | Sticky `ACTION_BATTERY_CHANGED` intent | None | No |
| `open_camera` | `MediaStore.ACTION_IMAGE_CAPTURE` or launch camera app | None (camera app handles its own) | No |
| `open_website` | `ACTION_VIEW` with `http/https` only | None | No |
| `open_settings` | `Settings.ACTION_*` panel intents | None | No |
| `remember_fact` / `recall_memory` / `forget_fact` | Encrypted local DB | App lock | No (visible in Privacy screen) |

Tools not in the list are not available to Claude.

---

## 7. Privacy and security design

**On the phone**

- **Encrypted database (SQLCipher):** chat history, task history, and memory facts. The passphrase is 256 random bits, created on first run, and wrapped by an AES-256-GCM key inside the Android Keystore. Without the phone's secure hardware, the database file is unreadable.
- **Encrypted settings and tokens:** YouTube OAuth tokens and app settings that matter live in Keystore-backed encrypted storage. Nothing sensitive in plain SharedPreferences.
- **Biometric lock:** when enabled, `BiometricPrompt` is required to open the app. Screens can be hidden from screenshots and the recent-apps preview. If biometrics are removed, the app falls back to the device PIN/pattern (and says so).
- **No silent recording:** audio is processed only after you tap the mic, or while the wake-word service is switched on. A visible status indicator and a permanent notification show when the microphone is in use. Audio is not saved to disk by default.
- **No hidden file access:** every sensitive permission is requested one at a time, with a plain-language explanation. Denying a permission only disables that feature. The app never uses Accessibility to click buttons or read other apps' screens in v1.
- **Confirmation is enforced in code:** the gate lives in `AssistantEngine`, not in the prompt. Messages, calls, and sharing always need your tap, even if the model forgets to ask.
- **Memory controls:** Privacy screen lists every stored fact and task; you can delete one item, clear one category, or wipe everything. Clearing data also rotates the encryption key.
- **Minimum data to Claude:** the proxy sends only what the request needs. Contacts and file lists stay on the phone. File names/descriptions go to Claude only when they are part of your request. Photos and videos are never uploaded to Claude without your action.
- **Audit log:** every tool run is recorded locally (tool, time, outcome) so you can see what the assistant did.

**On the server (Cloudflare Worker)**

- Anthropic API key stored as a Cloudflare secret, never in code, never in the APK.
- The app sends an app token (issued by you, stored on the phone after pairing). The Worker rejects requests without it. Per-device rate limit and a daily cap protect your Anthropic bill.
- The Worker only allows the chat endpoint. It does not accept arbitrary URLs or model parameters from the phone. Model name and max tokens are set on the server.
- The Worker does not log message content.
- Later (optional): add Firebase App Check or Play Integrity to make sure requests come from your real app. Not required for v1.

---

## 8. Screens and design

Black background (`#000000`), deep navy panels, electric blue (`#2E9BFF` / `#58C7FF`) glow, white text.

1. **AI Core (home):** glowing blue circle in the centre that breathes when idle, pulses faster while listening, and shows a live waveform ring from microphone levels. Big mic button below. Short status line: "Tap to speak" / "Listening…" / "Thinking…" / "Speaking…". Last reply text under the orb.
2. **Chat:** full conversation, user bubbles right, JARVIS bubbles left, tool cards showing what was done and whether it succeeded. Confirmation cards appear here and on the Core screen.
3. **Task history:** list of tasks with time, request, steps, and outcome (Done / Opened draft / Cancelled / Failed). Tap to see details.
4. **Integrations dashboard:** cards for Voice, WhatsApp, Phone, Files, YouTube, Phone tools. Each shows status: Enabled, Permission needed, Not connected. Tapping opens the right permission prompt or Google sign-in.
5. **Privacy:** app lock toggle, microphone indicator/toggle for wake word, permission list with Revoke buttons that open system settings, stored memory list with delete, export, and "Delete all my data".
6. **Settings:** wake word on/off and phrase, language (Auto / English / Hindi), voice speed, speech replies on/off, proxy URL, app version.

Bottom navigation on the Core screen: Core, Chat, Tasks, Integrations, Privacy. Settings from the top bar.

---

## 9. Voice design

**Speech to text:** `SpeechRecognizer` with partial results on, `EXTRA_RMS_CHANGED` for the waveform. Language: `en-IN` is the default because it handles Hinglish well; `hi-IN` is available in Settings. On Android 12+, try on-device recognition when available, fall back to the default recogniser. If recognition is not available on the phone, show a clear message and let the user type.

**Text to speech:** `TextToSpeech`. Pick a `hi-IN` voice when the reply is in Devanagari, `en-IN` for Latin script; fall back to any available voice and say so once. Speaking is interruptible (tap the orb to stop).

**Wake word ("Jarvis"):** Android has no public always-on wake-word API for third-party apps. So:

- Default mode: tap the mic button, or hold it for push-to-talk. Works on every phone, no extra battery use, no third-party account.
- Optional mode (Phase 5): a foreground service with a permanent notification runs a small on-device wake-word engine (Porcupine, free personal tier, needs a Picovoice access key). When it hears "Jarvis", it hands over to `SpeechRecognizer` for the command. The service only runs while you switch it on. It does not save audio. Android 14+ rules mean the service is started from the app while visible, with type `microphone`.

**Honest note:** recording audio continuously in the background without a visible notification is not allowed, and we will not do it. If the optional wake-word mode is off, nothing listens.

---

## 10. What is possible, what is not, and the official alternative

| Request | Reality on Android | What JARVIS AI does instead |
|---|---|---|
| Send WhatsApp messages completely automatically | WhatsApp has no public API for third-party apps to send messages from a personal number. Accessibility-service auto-clicking is against WhatsApp and Google Play rules, fragile, and a privacy risk. | Opens the official WhatsApp chat with the exact message pre-filled. You tap Send. For business automation, the official alternative is the WhatsApp Business Cloud API (needs a business account and opt-in). |
| Send images/videos to WhatsApp | Official share intent reaches WhatsApp's share screen. The user picks the contact. | `ACTION_SEND` with `FileProvider`, then the phone's share sheet. |
| "Papa ko call karo" | Possible. Contacts are readable with permission; `ACTION_CALL` dials directly after confirmation. | Confirmation card → direct call. Falls back to the dialer. |
| Distribute on Google Play with direct calling | `CALL_PHONE` is a restricted permission on Play; apps that are not dialers usually must use `ACTION_DIAL`. | Side-loading the APK works with direct call. If Play Store release matters, switch the setting to "open dialer" — one setting, no code change. |
| Always-on wake word | No official API. Needs a foreground service with a visible notification and a third-party or custom on-device engine; battery cost. | Tap-to-talk by default; opt-in wake-word service in Phase 5. |
| Control Wi-Fi, Bluetooth, airplane mode directly | Blocked on modern Android for normal apps. | Opens the correct Settings panel for you to tap. |
| Read other apps' screens via Accessibility | Technically possible, but powerful and easy to misuse. | Not used in v1. Any future screen-reading feature needs a separate, explicit opt-in and a clear purpose. |
| Create a reminder | No public "reminder" API. | AlarmManager + notification (official alarms API for alarms). |
| YouTube upload | Works with the official Data API v3, OAuth 2.0, resumable upload. Default quota is 100 uploads/day per project. Since Nov 2026 unverified projects can upload public/unlisted (no private lock). | Direct upload with consent + confirmation. Also "share to YouTube app" as a simpler zero-setup path. |
| Hindi TTS quality | Depends on the phone's installed TTS engine and Hindi voice data. | Detects missing Hindi voice, offers to open TTS settings, falls back to English voice reading Devanagari (or transliterates). |
| Claude "watching" a video to make a title | Claude API accepts images, not video. | Generates titles from the file name, date, your description, and an optional thumbnail image you choose to include. |

---

## 11. How we build it: phases and exit checks

I build one phase at a time. Each phase ends with a build and a clear check. We do not start the next phase until the check passes.

| Phase | What we build | Done when |
|---|---|---|
| **1. Architecture** | This document. | You approve the plan. |
| **2. Project setup** | Gradle files, manifest, theme, empty app shell, Cloudflare Worker folder. | Debug APK builds (`assembleDebug`) and installs; it opens a black "JARVIS AI" splash screen. |
| **3. UI** | Theme, orb, waveform, mic button, all 5 screens, navigation, fake data. | App builds; you can move between all screens and see the animated core. |
| **4. Claude brain** | Cloudflare Worker proxy, OkHttp streaming client, `AssistantEngine`, tool loop, confirmation gate, encrypted chat DB. Two simple tools first: `battery_status`, `open_website`. | You type "Kitni battery hai?" and get a real Claude answer based on your phone's real battery level; API key is not in the APK. |
| **5. Voice** | Speech recognition, TTS, waveform from mic levels, Core ↔ engine wiring; optional wake-word service. | You ask by voice "Battery kitni hai" and hear the spoken answer. |
| **6. Phone tools** | Contacts, call with confirmation, dialer, open app, alarm, reminder, battery, camera, website, settings panels, permission flow. | Each command in your list works on a real phone, or explains why not. |
| **7. WhatsApp** | Contact search, draft message via official link, share single/multiple images and videos, open chat. | Draft opens with the right contact and text; shared photo reaches WhatsApp; you tap Send. |
| **8. Video & YouTube** | Media search + picker, metadata generation, share to YouTube app, direct YouTube upload with OAuth. | A private test video uploads to your channel, or you decide to keep only the share-to-app path. |
| **9. Privacy & security** | SQLCipher encryption, Keystore, biometric lock, privacy screen (memory list, delete, wipe), audit log, rate-limit hardening. | App locks with fingerprint/face; data screen works; "delete all" really clears everything. |
| **10. Test & release** | Fixes from your phone tests, ProGuard/R8, release signing key, signed APK (+ AAB), install guide. | Signed release APK installs on your phone and passes the full test checklist. |

What I need from you along the way:

- **Phase 2–3:** nothing. I write and build in this workspace.
- **Phase 4:** an Anthropic account with API credit and a Cloudflare account (free). You save the Anthropic API key as a Freebuff project secret (Settings → Project settings → Secrets). I deploy the Worker with it; the key is never written into a file or the APK.
- **Phase 5–10:** a real Android phone (Android 8+) to test. The emulator cannot test real calls, WhatsApp, or YouTube. You install the debug APK on the phone (I will give exact steps).
- **Phase 8 (optional direct upload):** a Google Cloud project with YouTube Data API v3 enabled and an OAuth client. You add your own Google account as a test user. I will give click-by-click steps.

About building: I will try to build the APK here in this workspace using the Android command-line tools. That gives you a downloadable APK without installing Android Studio. If you prefer, you can also open the same project folder in Android Studio on your computer; both work because the project is standard. Final release signing happens in Phase 10. I keep the keystore out of the project files you might share.

---

## 12. Testing approach

- **Unit tests (small, fast):** SSE parsing, tool JSON schemas, conversation trimming, confirmation gate (a risky tool never runs without approval), memory delete logic.
- **Build checks:** every phase must compile and produce a debug APK.
- **Real-device checklist (Phase 10):** one line per user scenario, in English and Hindi, with expected result. You run it on your phone and send me the failures.
- **Failure behavior checks:** no network, proxy down, permission denied, contact not found, multiple contacts with the same name (the app asks which one), file too large, cancelled confirmation.

---

## 13. Cost estimate (so there are no surprises)

- Cloudflare Worker: free tier is enough for personal use.
- Anthropic API: pay per use. With Sonnet 5.5, a short voice request is typically a fraction of a cent; heavy daily use is a few dollars a month. The model is set on the proxy, so switching to Haiku 5.5 lowers the cost.
- YouTube Data API: free within the default quota.
- Everything else: free.

---

## 14. Decisions taken (change any of these if you want)

1. Proxy host: Cloudflare Worker.
2. Default Claude model: `claude-sonnet-5-5`; switchable on the proxy.
3. Default speech language: `en-IN` (Hinglish-friendly); Hindi selectable.
4. Default voice mode: tap-to-talk; wake word is opt-in in Phase 5.
5. WhatsApp: draft + user taps Send. No Accessibility auto-send.
6. Calls: direct call after confirmation, with dialer fallback.
7. Firebase: not used in v1.
8. App ID: `com.jarvis.ai`; minimum Android 8.0 (API 26).
