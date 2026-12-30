<div align="center">

# 🛡️ CallGuard — WhatsApp Call Touch Lock

### Auto screen lock for WhatsApp calls · Keep kids from ending, minimizing or touching a call

[![Android](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Version](https://img.shields.io/badge/Version-1.0.14-22C55E)](../../releases/latest)
[![Download APK](https://img.shields.io/badge/⬇_Download-CallGuard--v1.0.14.apk-16A34A)](../../releases/latest)

**CallGuard** protects your WhatsApp calls. When a WhatsApp call starts, a floating lock icon appears — touches are **not** locked yet, so the parent can tap the icon to lock the screen. While locked, your child cannot tap **End call**, **Minimize**, **Mute**, **Speaker** or any other button on the call screen. Tap the same lock icon to unlock. You can choose whether unlocking asks for a secret PIN or not.

No root. No ads. No tracking. Internet is used only to check for app updates on GitHub.

</div>

---

## 📸 Screenshots

| Setup checklist | Touch lock controls | Secret PIN pad |
|:---:|:---:|:---:|
| ![CallGuard setup screen](docs/screenshots/02-setup.png) | ![Touch lock controls and re-lock button](docs/screenshots/03-controls.png) | ![Centered PIN pad with Back option](docs/screenshots/05-pin-pad.png) |
| One-time permission checklist | Test lock, unlock tips and instant re-lock | Centered PIN keypad with **Back** to exit |

---

## ✨ Features

- 🔒 **Floating lock icon on WhatsApp calls** — a green lock icon appears the moment an audio or video call begins. Touches stay free until you tap it.
- 👆 **One tap to lock** — tap the green icon and the touches are locked. The icon turns red and stays on top of the shield.
- 🖐️ **Drag to move** — press and drag the lock icon anywhere on the screen; its position is saved for the next call.
- 🔒 **Lock any screen** — tap **Lock any screen** in the app to show the lock icon without a call, then tap it to lock touches on any app. Touch and hold the red icon (PIN if ON) to unlock.
- 🔁 **Reliability** — CallGuard restarts its protection service after a system kill or phone reboot, reconnects the notification listener automatically, and shows a battery-optimization warning with a direct “Allow in background” prompt.
- 👆 **Hold to unlock** — a single tap on the red icon does nothing. Touch and hold it for about 1 second to unlock. With PIN ON you must enter your 4–6 digit PIN; with PIN OFF it unlocks directly.
- 👶 **Kid-proof call protection** — while locked, blocks touches on the WhatsApp call screen: End call, Minimize, Mute, Speaker, video toggle and chat.
- 🔀 **PIN ON / OFF switch** — turn the PIN requirement on or off any time from the app.
- 🔑 **Hidden unlock gestures** — while locked, two-finger press & hold for 1 second, 5 quick taps in the top-left corner, or Volume Down ×3. They ask for the PIN if PIN is ON, otherwise they unlock directly.
- 🔔 **Notification control** — the CallGuard notification shows **Lock now** / **Unlock** buttons; no need to open the app.
- 🔄 **Auto clean-up** — the icon and shield remove themselves when the call ends.
- 🛡️ **Secure PIN storage** — PIN is stored as a salted PBKDF2-HMAC-SHA256 hash, never in plain text. 5 wrong tries trigger a 15-second lockout.
- 🧱 **Grid home screen** — every permission and tool is a tile with an icon and label; tap a tile to open it.
- ⬆️ **Check for update** — one tap checks the latest GitHub release and opens the APK download in your browser.
- 🔁 **Self-healing detection** — the app re-binds its notification listener and uses debounced call-end detection plus an accessibility timeout, so it does not get stuck or stop working until you clear app data.
- 🌐 **Private** — no analytics, no ads, no data collection. Internet access is used only for the **Check for update** button (reads the latest GitHub release and opens the APK download in your browser).
- 🪶 **Lightweight** — small native Kotlin app, Android 8.0+ (API 26+).

---

## 📥 Download & Install

1. Download the latest APK from the **[Releases page](../../releases/latest)**: `CallGuard-v1.0.14.apk`.
2. Open the APK on your Android phone and allow **Install unknown apps** if asked.
3. Open **CallGuard**. A PIN is optional: turn on **Ask for PIN to unlock** in the checklist if you want one (easy PINs like `1234` or `0000` are rejected).
4. Enable these permissions from the checklist:
   - **Notification access** — required, detects WhatsApp calls.
   - **Draw over other apps** — required, shows the touch shield.
   - **Notifications** — required, keeps the protection service running.
   - **Ignore battery optimization** — recommended.
   - **Backup detector (Accessibility)** — optional, for stricter ROMs and the Volume-key shortcut.
5. Tap **Test lock icon (15 seconds)** to try it instantly — tap the green icon to lock, touch and hold the red icon to unlock.

> Requires Android 8.0 (Oreo) or newer. Tested on Android 13/14 phones.

---

## 🎮 How to use

### During a call

1. A WhatsApp call starts → a **green lock icon** appears on the screen. Touches are **not** locked yet.
2. Tap the green icon → touches are locked. The icon turns **red**.
3. Touch and hold the red icon for about 1 second → unlock. A single tap does nothing. With **PIN ON** you must enter your PIN. With **PIN OFF** it unlocks directly.

### Hidden unlock gestures (while locked)

- **Press & hold with two fingers for 1 second** anywhere on the screen, **or**
- **Tap the top-left corner 5 times quickly**, **or**
- **Press Volume Down 3 times quickly** (if the backup detector is on)

With PIN ON these open the PIN pad. With PIN OFF they unlock directly.

### From the notification

- **Lock now** — locks touches during an active call.
- **Unlock** — asks for the PIN (if PIN is ON) or unlocks directly (if PIN is OFF).

### How detection works

1. **Call detection** — Android's `NotificationListenerService` detects an **ongoing/connected** WhatsApp call (ongoing call notification + call evidence such as mute, speaker or call duration). Opening WhatsApp, old missed-call notifications, or a ringing incoming call do not show the lock icon, so you can still answer the call. Message content is never read.
2. **Lock icon** — a small floating overlay (`SYSTEM_ALERT_WINDOW`) that detects a tap to lock, a touch-and-hold to unlock, and drag to move.
3. **Touch shield** — a full-screen overlay (`SYSTEM_ALERT_WINDOW`) consumes every touch before WhatsApp can receive it.
4. **Auto clean-up** — the icon and shield are removed when the call ends and appear again on the next call.

---

## ⚠️ Limitations (honest notes)

- This is a normal, non-root Android app. It **cannot** block system-level controls such as the status bar, notification shade, power button or system settings.
- All touches on the call screen and over other apps are blocked while locked. There is no visible "Disable" button in the notification; turning PIN off requires the PIN.
- If a child opens the notification shade and turns off **Draw over other apps**, the shield stops. For maximum protection, combine CallGuard with Android's **Screen Pinning** or parental controls.
- WhatsApp notification channels can differ by app version and language. CallGuard checks category, channel, `android.callType` and call keywords to stay reliable. On some custom ROMs, disable battery optimization.

---

## 🔐 Permissions

| Permission | Why CallGuard needs it |
|---|---|
| Notification access | Detect incoming and ongoing WhatsApp calls |
| Draw over other apps | Show the touch-blocking shield |
| Post notifications | Keep the foreground protection service alive |
| Ignore battery optimization | Prevent Android from killing call detection |
| Accessibility (optional) | Backup call detector and Volume-key shortcut |

CallGuard uses the internet only for the **Check for update** button: it reads the latest release info from GitHub and opens the APK download in your browser. No other data is sent.

---

## ❓ FAQ

**Does CallGuard work on WhatsApp calls?**
Yes. It auto-locks WhatsApp audio and video calls on Android 8.0+.

**Can my child end the call while CallGuard is locked?**
No. The touch shield blocks End call, Minimize, Mute and all other call buttons until the parent unlocks with the secret gesture and PIN.

**How do I stop CallGuard from locking a call?**
Touch and hold the red lock icon for about 1 second. Enter your PIN if PIN is ON; with PIN OFF it unlocks directly. Open the app and turn **Ask for PIN to unlock** off if you do not want a PIN.

**Does CallGuard read my WhatsApp messages?**
No. It only reads call notification metadata to detect an active call. No message content is read or sent. Internet is used only for the update check.

**Is root required?**
No root, no ADB, no PC needed.

**Why does the shield stop after some time on Xiaomi, Realme, Oppo or Vivo phones?**
Disable battery optimization for CallGuard and enable Autostart if your ROM has it. The optional backup detector also helps.

**Is CallGuard free?**
Yes, it is free and open source.

---

## 🛠️ Build from source

```powershell
$env:JAVA_HOME='C:\rea-apk\tools\jdk17'
& 'C:\rea-apk\tools\gradle-8.11.1\bin\gradle.bat' assembleRelease
```

Signed APK output: `app/build/outputs/apk/release/app-release.apk`.

Stack: Kotlin, Jetpack Compose (Material 3), Gradle 8.11, compileSdk 35, minSdk 26.

---

## ⭐ Rate CallGuard 5 stars

If CallGuard protects your calls, please give it **5 stars** — it helps other parents find the app:

- ⭐ **[Star this repository](../../stargazers)** and give it a **5-star rating**
- 🐛 Found a bug? Open an [issue](../../issues)
- 📣 Share CallGuard with other parents

**Thank you for the 5 stars! ⭐⭐⭐⭐⭐**

---

## 📄 License

Free to use and share. Please keep the credit to CallGuard.
