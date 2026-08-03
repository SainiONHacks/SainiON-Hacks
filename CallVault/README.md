# CallVault 📞🔒

An Android call-recording and recording-management app, built **honestly around what the operating system actually allows**. It records your own cellular calls where the device permits, and gives you a clean vault to organise, search, star, tag (and — Phase 2 — transcribe) them.

> ⚠️ **Read [RECORDING_LIMITATIONS](#-what-this-app-can-and-cannot-do) before anything else.** If you came here to silently record WhatsApp calls, that is not technically possible on any non-rooted phone and this app does not pretend otherwise.

---

## ✨ What this app *can* and *cannot* do

| Call type | Can it be recorded? | How |
|---|---|---|
| **Cellular (phone network) call** | ✅ Both sides | `VOICE_CALL` source where the ROM allows it; otherwise **auto-speakerphone** so the mic hears both sides |
| **WhatsApp / Signal / Telegram / FB Messenger call** | ✅ Both sides **via auto-speakerphone**; ❌ not by tapping the stream | The audio stream is end-to-end encrypted and no API exposes it — but with **speaker on**, the mic captures both sides *acoustically*. The call is audible on the loudspeaker |
| **Google Meet / Zoom / other VoIP** | ✅ via auto-speakerphone | Same acoustic approach |

> The **auto-speakerphone** toggle (on by default) is the key to recording app/VoIP calls. It forces the loudspeaker on the moment recording starts and restores your audio routing when the call ends. Trade-off: the call plays out loud, and quality is lower than a direct tap. There is **no** software way to record the remote party of a VoIP call *without* speaker — the encrypted stream is off-limits to every app.

### 🎙️ Dual recording (both sides, one phone)

The "**Dual Rec**" tab records **both sides of a call on this same phone** — no second device:

1. Open CallVault → **Dual Rec** → tap **record**.
2. The app turns the **loudspeaker on**, so the mic hears both your voice and the other person's.
3. Place or answer your call (cellular or **WhatsApp/VoIP**). Tap stop → it's saved to the vault.

This is the single-phone way to capture the remote party of a WhatsApp/VoIP call — the app can't auto-detect those calls and can't tap their encrypted stream, so you start recording manually and the speaker+mic path captures both sides into one file. Keep the room quiet for best quality.

### The Android reality (why "record everything" apps don't work anymore)

- **Android 10 (API 29)** removed the ability for third-party apps to reliably capture the *remote* party of a call.
- **Android 11 (API 30)** closed the Accessibility-service audio workaround.
- **Google Play policy (May 2022)** bans apps that use the Accessibility API for call recording — which is why the surviving recorders are OEM dialers or sideloaded APKs.
- On devices where `VOICE_CALL` is blocked, CallVault falls back to the microphone and **tells you** (a warning appears in the recording notification: *"this device only captures your side of the call"*). No silent half-recordings.

This app is distributed as a **sideloaded APK**, not via the Play Store, because of the policy above.

---

## ⚖️ Legal & consent

Call-recording law varies by country and (in the US) by state:

- **All-party / two-party consent** jurisdictions require every participant to be informed.
- **One-party consent** jurisdictions require only that you (a participant) consent.

CallVault:
- Shows a **consent notice on first launch** that you must acknowledge.
- Keeps a **persistent, non-dismissable notification** on screen for the entire recording — deliberately visible, not stealthy.
- Stores everything **locally** in app-private storage; nothing is uploaded.

**You are responsible for complying with the law where you and the other party are located.** This project is provided for lawful, personal-archive use.

---

## 🏗️ Architecture

```
PhoneStateReceiver ──(OFFHOOK/IDLE)──▶ CallRecordingService (foreground, mic type)
                                            │
                                            ▼
                                       AudioRecorder  ── writes ──▶ app-private .m4a
                                            │
                                            ▼
                                   RecordingRepository ──▶ Room (metadata index)
                                            │
                                            ▼
                          RecordingsViewModel ──▶ Compose UI (list / search / play)
```

| Layer | Files |
|---|---|
| Call detection | `receiver/PhoneStateReceiver.kt` |
| Recording lifecycle | `service/CallRecordingService.kt` |
| Audio capture + source fallback | `recorder/AudioRecorder.kt` |
| Storage paths | `util/Storage.kt` |
| Persistence | `data/` (Room: `Recording`, `RecordingDao`, `AppDatabase`, `RecordingRepository`) |
| UI | `MainActivity.kt`, `ui/` (Compose + Material 3) |

**Stack:** Kotlin · Jetpack Compose · Material 3 · Room · Coroutines · WorkManager (Phase 2) · min SDK 26, target SDK 34.

---

## 🚀 Building

The Gradle **wrapper jar** is not committed (binary). Generate it once, then build:

```bash
cd CallVault
gradle wrapper            # or just open the folder in Android Studio, which does this for you
./gradlew assembleDebug
```

Install on a device:

```bash
./gradlew installDebug
```

> Easiest path: **open `CallVault/` in Android Studio (Koala or newer)** and hit Run. It provisions the wrapper, SDK, and dependencies automatically.

After install, grant **Microphone**, **Phone**, **Call log** and **Notifications** permissions when prompted. Recording of the *remote* party depends on your device/ROM (see the table above).

---

## 🗺️ Roadmap (phased)

**Phase 1 — Recorder core** ✅ *(this scaffold)*
- [x] Auto start/stop on call state via broadcast receiver + foreground service
- [x] Audio-source fallback with honest "local-only" warning
- [x] **Auto-speakerphone** to capture both sides of any call (incl. WhatsApp/VoIP), with user toggle
- [x] **Dual recording** (single phone): manual tap-to-record that forces speaker so both sides land in one file (works for WhatsApp/VoIP)
- [x] Room-backed vault: list, search, play, star, delete, tag
- [x] First-run consent notice + persistent recording notification

**Phase 2 — Vault + transcription**
- [ ] On-device transcription (Whisper / `SpeechRecognizer`) via a WorkManager job
- [ ] Full-text search over transcripts (migrate to Room FTS4)
- [ ] Import recordings already made by the OEM dialer
- [ ] Encrypted-at-rest storage (SQLCipher + file encryption)

**Phase 3 — Backup & polish**
- [ ] Optional user-controlled cloud backup (their own Drive)
- [ ] Waveform seek-bar player, playback speed
- [ ] Auto-cleanup policy (keep starred, age-out the rest)
- [ ] Contact-name resolution from the call log

---

## 📁 Project layout

```
CallVault/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/sainion/callvault/
        │   ├── CallVaultApp.kt
        │   ├── MainActivity.kt
        │   ├── data/           # Room entities, DAO, repository
        │   ├── receiver/       # PhoneStateReceiver
        │   ├── service/        # CallRecordingService (foreground)
        │   ├── recorder/       # AudioRecorder (MediaRecorder wrapper)
        │   ├── util/           # Storage
        │   └── ui/             # Compose screens, ViewModel, theme, player
        └── res/                # icons, strings, theme
```

---

*Built to be transparent about a domain full of apps that over-promise. If a feature isn't in the table above as ✅, the OS won't let any app do it — including this one.*
