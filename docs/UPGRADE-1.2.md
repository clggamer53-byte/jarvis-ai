# JARVIS AI 1.2.0-beta — Iron Man HUD + Indian Voice Upgrade

This upgrade builds on the working 1.1.0-beta app. No working feature was removed.
Every change is inside the existing project.

## 1. What changed

### A. JARVIS personality (AI brain)
File: `app/src/main/java/com/jarvis/ai/domain/engine/SystemPrompt.kt`
- JARVIS is now written as Tony Stark's calm, sharp, lightly witty assistant.
- Always calls the user "Sir" (also in Hindi / Hinglish replies).
- Short spoken replies (1 to 3 sentences, no markdown or emoji).
- Understands intentions, uses conversation context for follow-ups.
- Asks one clear question when the request is unclear.
- Works as an agent: plan, call tools, check results, recover from errors, then give a short summary.
- Follows the YouTube upload flow: list videos, ask which one, make title + description, open upload with a preview and confirmation card.
- Saves user preferences to memory with `remember_fact` (never passwords or OTPs).

### B. Autonomous agent loop
File: `app/src/main/java/com/jarvis/ai/domain/engine/AssistantEngine.kt`
- Up to 8 tool rounds (was 6).
- New callbacks `onToolStart(name)` and `onToolEnd(name, ok)` show each tool step on the HUD.
- The AI sees every tool result, so it checks success and tries another way when a tool fails.
- Recent tasks are passed to the prompt as ongoing project context.

### C. Indian voice system
Files:
- `backend/claude-proxy/src/voices.ts` (new)
- `backend/claude-proxy/src/index.ts` (route `/v1/tts`)
- `app/src/main/java/com/jarvis/ai/voice/tts/VoiceProfiles.kt` (new)
- `app/src/main/java/com/jarvis/ai/voice/tts/TtsManager.kt` (rewritten)

What it does:
- Four presets: **Indian Male (default)**, **Indian Female**, **Hinglish**, **Hindi**.
- The phone sends only a preset name. The Worker maps it to an ElevenLabs Indian voice.
  The ElevenLabs key stays on the Worker and never goes inside the APK.
- The Worker calls the ElevenLabs **streaming** endpoint
  (`/v1/text-to-speech/{voice_id}/stream?output_format=mp3_44100_128`) with
  `eleven_multilingual_v2` (supports Hindi and English).
- If an account cannot use a shared-library voice, the Worker retries once with a
  premade voice, so JARVIS still speaks.
- The app splits long replies into sentences. It fetches the next sentence while the
  current one plays, so JARVIS starts speaking sooner.
- Speed, pitch and volume apply to both ElevenLabs and the phone TTS fallback.
- Phone TTS fallback prefers an installed Indian English (`en-IN`) or Hindi (`hi-IN`) voice,
  and a male voice when the preset is Indian Male or Hindi.
- Settings has a **Preview voice** button, so you can hear Hindi, English and Hinglish.

Default voice IDs (can be changed in `wrangler.toml` or the Cloudflare dashboard):

| Preset | Voice | Worker var |
| --- | --- | --- |
| `indian_male` | Aakash (deep Hindi male) | `ELEVENLABS_VOICE_INDIAN_MALE` |
| `indian_female` | Kalki M (calm Hindi female) | `ELEVENLABS_VOICE_INDIAN_FEMALE` |
| `hinglish` | Rohit (natural Hindi male) | `ELEVENLABS_VOICE_HINGLISH` |
| `hindi` | Ekansh (clear Hindi male) | `ELEVENLABS_VOICE_HINDI` |

### D. Voice settings
File: `app/src/main/java/com/jarvis/ai/data/prefs/AppPrefs.kt`, `features/settings/SettingsScreen.kt`
- Voice profile: Indian Male / Indian Female / Hinglish / Hindi.
- Speaking speed 0.70x to 1.30x.
- Voice pitch 0.80 to 1.20.
- Voice volume 10% to 100%.
- Preview voice button.
- Continuous conversation switch: after JARVIS finishes speaking, the mic opens again.
- All values are stored in local prefs.

### E. Iron Man HUD
File: `app/src/main/java/com/jarvis/ai/features/core/AiCoreScreen.kt`
- Rotating holographic rings, tick bezel, counter-rotating segments and radar sweep.
- Glowing blue core that grows with the real microphone level.
- Real-time waveform: microphone level while listening, lively animation while speaking.
- Status colours: cyan for listening, amber for processing, red when mic is muted.
- System dashboard: battery %, link (online / offline), voice engine, wake word.
- Task execution panel: each tool step shows running, done or failed.
- Listening, processing and speaking animations.
- Mute button (emergency microphone shutdown) next to the mic button.
- Tap the mic while JARVIS speaks to interrupt it and give a new command.

### F. Voice control upgrades
Files: `core/AssistantController.kt`, `voice/wake/WakeWordService.kt`, `features/privacy/PrivacyScreen.kt`
- Microphone mute switch in Privacy, plus the red MUTE button on the HUD.
  Mute stops listening, stops the wake word service and turns the HUD state red.
- Wake word ack is now "Ji Sir, boliye." (Hinglish).
- Barge-in: tap the mic while JARVIS is speaking.

### G. Other
- App version: `1.2.0-beta` (versionCode 6).
- New icon: `app/src/main/res/drawable/ic_mic_off.xml`.
- Chat header now says "Own AI brain + web search".

## 2. Honest limits

- **Real YouTube Data API upload from the phone is not included.** It needs Google OAuth
  sign-in and a verified API project, and the API key / client secret must not sit in the
  APK. JARVIS prepares the video, title and description, shows a preview, asks for your
  confirmation and opens the YouTube app where you tap Upload. A phone-side direct upload
  can be added later with OAuth through the Worker.
- **No /dev/kvm on this build machine**, so the APK and voice were not run on an emulator
  or a real phone here. Build checks and the Worker route tests passed.
- **Pitch** for ElevenLabs audio is applied on the phone with Android `PlaybackParams`.
  Some phones ignore it; then the original pitch is used. Pitch always works on the phone
  TTS fallback.
- Shared-library ElevenLabs voices may need to be added to your ElevenLabs account
  (Voice Library → Add). If not, the Worker falls back to the premade voice and the phone
  TTS still uses an Indian voice.

## 3. How to build the updated APK

On this machine (or any machine with JDK 21 and Android SDK 37):

```bash
export JAVA_HOME="$HOME/tools/jdk-21.0.13.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME="$HOME/android-sdk"
./gradlew assembleDebug --no-daemon --console=plain
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
GitHub Actions also rebuilds it on every push to `main` and updates the
`debug-latest` release.

## 4. How to update the Worker

```bash
cd backend/claude-proxy
npm install
npx wrangler deploy --yes
```

Make sure these Worker secrets exist (Cloudflare dashboard → Worker → Settings → Variables
and Secrets, or `npx wrangler secret put NAME`):

- `APP_TOKEN` (required)
- `GEMINI_API_KEY` (free key from aistudio.google.com/apikey) or `ANTHROPIC_API_KEY`
- `ELEVENLABS_API_KEY` (for the Indian ElevenLabs voice)
- optional: `TAVILY_API_KEY`, `BRAVE_SEARCH_API_KEY`

Then in the app: Settings → Test connection. It should show `Natural voice ready`.
Open Settings → VOICE — INDIAN → pick a profile → tap **Preview voice**.
