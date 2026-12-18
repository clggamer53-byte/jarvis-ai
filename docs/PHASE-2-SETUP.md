# JARVIS AI — Phase 2: Project setup and first install

Status: **done**. A debug APK builds and is ready to install.
APK: `dist/jarvis-ai-debug-v0.1.0.apk` (about 13 MB).
Source zip: `dist/jarvis-ai-phase2-source.zip` (small, for Android Studio).

---

## 1. What you get in this phase

A real Android Studio project that builds an installable app:

- App name: **JARVIS AI**
- App ID: `com.jarvis.ai`
- Version: `0.1.0` (version code 1)
- Runs on Android 8.0 and newer (minSdk 26), targets Android 16 (targetSdk 36)
- Opens on a **black splash screen**: a pulsing blue ring with a bright core, the text "JARVIS AI", a thin blue line, the tagline "PERSONAL AI ASSISTANT", and a softly pulsing "Starting up…" at the bottom.
- No white flash when the app opens. On Android 12+ the system start screen is black with the JARVIS ring.
- Only one permission is declared: `INTERNET`. It is not used yet. The app asks for nothing.

The screen stays on the splash on purpose. Phase 3 turns it into the real AI Core screen.

---

## 2. Build tools (versions are fixed in the project)

| Tool | Version | Note |
|---|---|---|
| Android Gradle plugin | 9.3.3 | Builds the app. |
| Gradle | 9.7.0 | Runs the build. The project includes the Gradle wrapper (`gradlew`), so you do not install Gradle yourself. |
| Kotlin | 2.4.21 | With AGP 9, Kotlin support is built in, so there is no separate Kotlin plugin. |
| Compose BOM | 2026.12.00 | Compose 1.13.1 libraries. |
| compileSdk | 37.1 | Required by Compose 1.13.1. |
| targetSdk | 36 | Android 16. |
| minSdk | 26 | Android 8.0. |
| JDK | 17 or newer | I built with JDK 21. Android Studio's own JDK works. |
| Build Tools | 36.0.0 | |
| Platform Tools | latest | Needed for `adb`. |

The version numbers are all in one file: `gradle/libs.versions.toml`.

---

## 3. What was created (and where)

```
JarvisAI/
├── settings.gradle.kts              ← names the app module, sets library sources
├── build.gradle.kts                 ← declares the two plugins
├── gradle.properties                ← build memory, AndroidX flag
├── .gitignore                       ← keeps build output and signing keys out of git
├── gradlew / gradlew.bat            ← the Gradle wrapper (run the build here)
├── gradle/
│   ├── libs.versions.toml           ← every library version in one place
│   └── wrapper/                     ← wrapper jar and properties (Gradle 9.7.0)
├── docs/
│   ├── PHASE-1-ARCHITECTURE.md
│   └── PHASE-2-SETUP.md             ← this file
├── dist/
│   ├── jarvis-ai-debug-v0.1.0.apk   ← install this on your phone
│   └── jarvis-ai-phase2-source.zip  ← download this to open in Android Studio
├── keystore/                        ← empty now; release signing key goes here in Phase 10 (not in git)
├── backend/
│   └── claude-proxy/
│       ├── wrangler.toml            ← Cloudflare settings (code comes in Phase 4)
│       ├── README.md
│       └── src/                     ← empty now; Worker code comes in Phase 4
└── app/
    ├── build.gradle.kts             ← app ID, SDK versions, dependencies
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── values/colors.xml, strings.xml, themes.xml
        │   │   ├── values-v31/themes.xml            ← black Android 12+ start screen
        │   │   ├── drawable/ic_jarvis_mark.xml      ← the ring mark (icon + splash)
        │   │   └── mipmap-anydpi-v26/ic_launcher*.xml
        │   └── java/com/jarvis/ai/
        │       ├── JarvisApp.kt                     ← Application class (empty for now)
        │       ├── MainActivity.kt                  ← shows the splash screen
        │       ├── core/ui/theme/Color.kt, Type.kt, Theme.kt
        │       └── features/splash/SplashScreen.kt  ← black JARVIS AI splash
        ├── test/java/com/jarvis/ai/                 ← empty; tests come with the logic
        └── androidTest/java/com/jarvis/ai/          ← empty
```

The full package tree from the architecture doc exists now. Folders whose code comes in later phases hold a `.gitkeep` file so the empty folder is kept:

`core/ui/components`, `core/util`, `data/remote`, `data/local/entities`, `data/secure`, `domain/model`, `domain/engine`, `domain/tools/{contact,whatsapp,phone,files,youtube,device,memory}`, `platform/youtube`, `voice/{speech,tts,wake}`, `features/{chat,history,privacy,integrations,settings}`, `di`.

Two notes:

- **Hilt (dependency injection) is added in Phase 4**, not now. There is nothing to inject yet, and adding it now only adds build risk. `JarvisApp.kt` is where it will start.
- `features/splash/` is one folder more than the Phase 1 tree, because the splash is its own screen.

---

## 4. Install the APK on your phone

**Easiest way: GitHub Actions build (no computer needed).**

1. On your phone, open this link in Chrome or any browser:
   <https://github.com/clggamer53-byte/jarvis-ai/releases/download/debug-latest/jarvis-ai-debug.apk>
2. Chrome asks before downloading an APK. Tap **Download anyway** / **Keep**.
3. Open the **Files** app → **Downloads** → tap `jarvis-ai-debug.apk` (long-press → **Open with** → **Package Installer** if a simple tap does nothing).
4. If Android asks, allow **Install unknown apps** for the app you opened it from (**Settings → Apps → Special app access → Install unknown apps**).
5. If Play Protect shows a warning, tap **More details → Install anyway**.
6. Open **JARVIS AI**. You should see the black screen with the glowing blue ring, "JARVIS AI", and "Starting up…" pulsing at the bottom.

**Option B: install with USB and adb (if you have a computer)**

1. On the phone: **Settings → About phone → tap Build number 7 times** to unlock Developer options.
2. **Settings → Developer options → turn on USB debugging**.
3. Connect the phone to the computer with a USB cable. Tap **Allow** on the phone.
4. On the computer, in the project folder, run:

```bash
adb install -r dist/jarvis-ai-debug-v0.1.0.apk
```

If `adb` is not found, install Android SDK Platform-Tools, or use Android Studio (Option C).

**Option C: run from Android Studio**

1. Install the **latest Android Studio** (it must support AGP 9.3; older versions will ask to update).
2. Download [jarvis-ai-phase2-source.zip](dist/jarvis-ai-phase2-source.zip) and unzip it, or clone the GitHub repo. You get a folder named `JarvisAI` with `settings.gradle.kts` inside it.
3. Android Studio → **Open** → choose the `JarvisAI` folder. Wait for "Gradle sync" to finish. It downloads the libraries the first time.
4. Connect your phone by USB with USB debugging on, or start an emulator.
5. Press the green **Run** button.

---

## 5. Build it yourself from the command line

From the project folder:

```bash
# Point the build at Java 17+ and the Android SDK, then build.
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```

On Windows use `gradlew.bat assembleDebug`.

What you need installed for a command-line build:

- JDK 17 or newer (I used Temurin 21).
- Android SDK with: `platforms;android-37.1`, `build-tools;36.0.0`, `platform-tools`.
  With the Android command-line tools: `sdkmanager "platforms;android-37.1" "build-tools;36.0.0" "platform-tools"`.

The APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

### Cloud build on GitHub Actions

Every push to `main` runs `.github/workflows/build-apk.yml`. You can also start it by hand: GitHub repo → **Actions** → **Build debug APK** → **Run workflow**. The workflow:

- sets up JDK 21, the Android SDK packages and Gradle 9.7.0,
- builds the debug APK,
- uploads it as the `jarvis-ai-debug-apk` workflow artifact, and
- attaches it to the rolling `debug-latest` pre-release as `jarvis-ai-debug.apk` (the link in section 4).

---

## 6. What I checked

- `./gradlew assembleDebug` → **BUILD SUCCESSFUL**. APK size 13.0 MB.
- APK contents via `aapt2`: package `com.jarvis.ai`, versionName `0.1.0`, versionCode `1`, label "JARVIS AI", launch activity `com.jarvis.ai.MainActivity`, compileSdk 37.1, targetSdk 36, minSdk 26, permission `INTERNET` only.
- APK signature via `apksigner`: valid, signed with the standard Android debug key.

**Not checked:** I did not see the screen on a phone or emulator. This workspace has no hardware acceleration for an Android emulator. The splash layout is compiled and in the APK, but its look on your screen is unconfirmed until you install it. Please install and tell me if anything looks wrong (for example, the title too wide on a small screen).

---

## 7. Common problems and fixes

| Problem | Fix |
|---|---|
| "App not installed" / "Package appears to be invalid" | The file did not finish copying. Copy the APK again, check its size is about 12.5 MB. |
| "App not installed as package conflicts with an existing installation" | You already have JARVIS AI installed with a different signing key. Uninstall the old JARVIS AI first, then install again. |
| Play Protect blocks the install | Tap **More details → Install anyway**. This is a debug-signed app outside Google Play. |
| Tapping the APK file does nothing | Long-press the file → **Open with** → **Package Installer**. Allow **Install unknown apps** for the app you opened it from. On Android 16 turn off **Advanced Protection** if it is on. |
| Phone is Android 7 or older | The app needs Android 8.0 or newer. |
| White flash when opening the app | Tell me the phone model and Android version; the start theme may need a phone-specific fix. |

---

## 8. Next step

**Phase 3 — User interface:** theme and components, the real AI Core screen with the glowing orb and voice waveform, mic button, Chat, Task History, Integrations, Privacy, Settings, bottom navigation and sample data. The splash becomes a short start animation that opens the Core screen.

Before Phase 3, install the APK on your phone and tell me: does the black JARVIS AI screen show correctly?
