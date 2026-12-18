# JARVIS AI

A personal AI assistant for Android. Voice-first, bilingual (Hindi / English / Hinglish), privacy-focused.

Current status: **Phase 3 complete** — app UI preview: AI Core (orb, waveform, mic button), Chat, Task History, Integrations, Privacy and Settings screens, with a short splash intro.
Next: Phase 4 — Claude proxy, real answers and encrypted chat history (needs an Anthropic API key and a Cloudflare account).

- GitHub repo: <https://github.com/clggamer53-byte/jarvis-ai>
- **Download the latest debug APK:** <https://github.com/clggamer53-byte/jarvis-ai/releases/download/debug-latest/jarvis-ai-debug.apk>
  (GitHub Actions builds it on every push. The same file is also attached to the `debug-latest` pre-release.)
- Phase 3 details: [docs/PHASE-3-UI.md](docs/PHASE-3-UI.md)
- Install steps and Phase 2 details: [docs/PHASE-2-SETUP.md](docs/PHASE-2-SETUP.md)
- Architecture and full plan: [docs/PHASE-1-ARCHITECTURE.md](docs/PHASE-1-ARCHITECTURE.md)

## Build

```bash
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

Or open the folder in the latest Android Studio and press Run.

## Cloud build (GitHub Actions)

`.github/workflows/build-apk.yml` builds the debug APK on every push to `main`
and on manual runs (Actions tab → Build debug APK → Run workflow). The APK is:

- attached to the workflow run as the `jarvis-ai-debug-apk` artifact, and
- uploaded to the rolling `debug-latest` pre-release as `jarvis-ai-debug.apk`
  (direct link above).

## Tech

Kotlin · Jetpack Compose (Material 3) · AGP 9.3.3 · Gradle 9.7.0 · Kotlin 2.4.21 · compileSdk 37.1 · minSdk 26 · targetSdk 36 · Claude API via a Cloudflare Worker proxy (Phase 4).
