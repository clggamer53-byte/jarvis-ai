# Phase 3 — App UI (Core, Chat, History, Integrations, Privacy, Settings)

Phase 3 turns the black splash screen into a working app shell. It is the
visual layer only: the Claude brain, voice and phone tools join in later phases.
The screens say clearly when a control is a preview, so nothing pretends to
work.

## What you get

| Screen | Where | What it does now |
| --- | --- | --- |
| Splash intro | App start | Shows the black JARVIS AI intro for 1.6 s, then fades to the Core screen. |
| AI Core | Bottom tab **Core** | Glowing blue orb, animated waveform, mic button, quick questions. The shield icon opens Privacy. |
| Chat | Bottom tab **Chat** | Message bubbles and a text box. Sending a message shows a fixed preview reply (no real AI yet). |
| Task History | Bottom tab **Tasks** | Sample task rows with a filter: All / Done / Waiting for you. |
| Integrations | Bottom tab **Tools** | Cards for Claude, Voice, Phone tools, Calls, WhatsApp and YouTube, each with the phase where it turns on. |
| Privacy | Shield icon on Core, or Settings → Privacy & security | Memory preview buttons, three saved switches, and a list of what JARVIS never does. |
| Settings | Bottom tab **Settings** | Reply language (Auto / English / Hindi), "Speak replies aloud" switch, links to Privacy and Integrations, app info. |

Quick questions on the Core screen ("Battery status", "Open YouTube",
"WhatsApp Amit", "My tasks") open Chat and send that line as a preview
message.

The switches on Privacy and Settings are saved on the phone with
SharedPreferences and survive restarts. They take effect when their feature is
built: storage in Phase 4, voice in Phase 5, lock screen in Phase 9.

## Files added or changed

All paths are inside `app/src/main/java/com/jarvis/ai/` unless stated.

```
MainActivity.kt                      now opens JarvisRoot()
core/navigation/JarvisRoot.kt        splash → home, bottom bar, tab switching, Back handling
core/ui/components/Common.kt         shared pieces: background, card, top bar, chip, buttons, switch row
core/ui/theme/Color.kt               extra colours (panels, lines, green, amber, red)
core/ui/theme/Type.kt                extra text styles
data/prefs/AppPrefs.kt               saved settings (language, voice, history, lock, wake word)
features/splash/SplashScreen.kt      calls onFinished after 1.6 s
features/core/AiCoreScreen.kt        AI Core screen (orb, waveform, mic, quick asks)
features/chat/ChatScreen.kt          Chat screen
features/history/HistoryScreen.kt    Task History screen
features/integrations/IntegrationsScreen.kt  Integrations screen
features/privacy/PrivacyScreen.kt    Privacy screen
features/settings/SettingsScreen.kt  Settings screen
```

Also changed:

- `app/src/main/res/drawable/ic_*.xml` — 12 small vector icons (core, chat,
  history, integrations, settings, shield, mic, send, back, chevron, check, lock).
- `app/src/main/AndroidManifest.xml` — `windowSoftInputMode="adjustResize"` so the
  chat input stays above the keyboard.
- `app/build.gradle.kts` — version `0.3.0` (versionCode 3).

No new libraries were added. Navigation uses simple Compose state and the
Android Back handler.

## Build

GitHub builds the APK on every push to `main` and updates the release:

https://github.com/clggamer53-byte/jarvis-ai/releases/download/debug-latest/jarvis-ai-debug.apk

Local build (if the JDK 21 and Android SDK are installed):

```
./gradlew assembleDebug --no-daemon --console=plain
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## How to check on the phone

1. Install the new APK over the old one (same debug key, so it updates in place).
2. The black JARVIS AI splash shows for about 1.6 seconds.
3. The Core screen opens: blue glowing orb, moving waveform, blue mic button.
4. Tap the mic: a blue line says voice arrives in Phase 5.
5. Tap "Battery status": Chat opens and sends that line; a preview reply comes back.
6. Type anything in Chat and press the blue send button.
7. Visit Tasks, Tools, Settings and Privacy. Change a switch, close the app,
   open it again and check that the switch stayed.
8. From Core or Settings open Privacy. Press the phone Back button: you return
   to the tab you came from.

## Not built yet (next phases)

- Phase 4: Claude proxy, real answers, tool loop, encrypted chat history.
- Phase 5: speech-to-text, text-to-speech, wake word.
- Phase 6–8: phone tools, WhatsApp drafts, YouTube.
- Phase 9: biometric lock, memory view/delete, full privacy hardening.
