<div align="center">

# 🛡️ CallGuard — WhatsApp Call Touch Lock

### Auto screen lock for WhatsApp calls · Keep kids from ending, minimizing or touching a call

[![Android](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Version](https://img.shields.io/badge/Version-1.0.8-22C55E)](../../releases/latest)
[![Download APK](https://img.shields.io/badge/⬇_Download-CallGuard--v1.0.8.apk-16A34A)](../../releases/latest)

**CallGuard** locks the touch screen automatically when a WhatsApp call starts. Your child cannot tap **End call**, **Minimize**, **Mute**, **Speaker** or any other button on the call screen. Only a parent who knows the secret gesture **and** the secret PIN can unlock the screen.

No root. No ads. No internet permission. No data collection.

</div>

---

## 📸 Screenshots

| Setup checklist | Touch lock controls | Secret PIN pad |
|:---:|:---:|:---:|
| ![CallGuard setup screen](docs/screenshots/02-setup.png) | ![Touch lock controls and re-lock button](docs/screenshots/03-controls.png) | ![Centered PIN pad with Back option](docs/screenshots/05-pin-pad.png) |
| One-time permission checklist | Test lock, unlock tips and instant re-lock | Centered PIN keypad with **Back** to exit |

---

## ✨ Features

- 🔒 **Auto touch lock on WhatsApp calls** — an invisible full-screen shield starts the moment an audio or video call begins.
- 👶 **Kid-proof call protection** — blocks touches on the WhatsApp call screen: End call, Minimize, Mute, Speaker, video toggle and chat.
- 🚫 **No accidental call drop** — children cannot end, cut or minimize an important call.
- 🔑 **Secret gesture + secret PIN** — unlock with a two-finger press & hold, 5 quick taps in the top-left corner, or Volume Down ×3, then your 4–6 digit PIN.
- ♻️ **Re-lock during the same call (no PIN)** — tap the floating lock icon **3 times** to lock the call again, or use the notification (**Re-lock now**).
- 🔔 **Notification control** — tap the CallGuard notification or its **Re-lock now** action button; no need to open the app.
- 🔄 **Auto re-arm** — the shield removes itself when the call ends and comes back on the next call.
- 🛡️ **Secure PIN storage** — PIN is stored as a salted PBKDF2-HMAC-SHA256 hash, never in plain text. 5 wrong tries trigger a 15-second lockout.
- 🧪 **Test mode** — test the touch shield for 15 seconds without waiting for a real call.
- 🌐 **Offline & private** — no internet permission, no analytics, no ads.
- 🪶 **Lightweight** — small native Kotlin app, Android 8.0+ (API 26+).

---

## 📥 Download & Install

1. Download the latest APK from the **[Releases page](../../releases/latest)**: `CallGuard-v1.0.8.apk`.
2. Open the APK on your Android phone and allow **Install unknown apps** if asked.
3. Open **CallGuard** and create a 4–6 digit secret PIN (easy PINs like `1234` or `0000` are rejected).
4. Enable these permissions from the checklist:
   - **Notification access** — required, detects WhatsApp calls.
   - **Draw over other apps** — required, shows the touch shield.
   - **Notifications** — required, keeps the protection service running.
   - **Ignore battery optimization** — recommended.
   - **Backup detector (Accessibility)** — optional, for stricter ROMs and the Volume-key shortcut.
5. Tap **Test touch lock (15 seconds)** to try the shield instantly.

> Requires Android 8.0 (Oreo) or newer. Tested on Android 13/14 phones.

---

## 🎮 How to use

### Unlock during a call (parents only)

First do **one** hidden trigger:

- **Press & hold with two fingers for 1 second** anywhere on the screen, **or**
- **Tap the top-left corner 5 times quickly**, **or**
- **Press Volume Down 3 times quickly** (if the backup detector is on)

Then enter your **PIN**. The shield opens for this call only. The next call locks again automatically.

### Lock again during the same call (no PIN needed)

- Tap the floating **lock icon** (top-left) **3 times quickly**
- Tap **Re-lock now** in the CallGuard notification, **or** tap the notification itself while unlocked
- Tap the top-left corner **5 times quickly**
- Two-finger press & hold for 1 second in the top-left corner
- Press Volume Down 3 times quickly
- Open the app and tap **Re-lock now (same call)**

### How detection works

1. **Call detection** — Android's `NotificationListenerService` locks only when an **ongoing/connected** WhatsApp call is detected (ongoing call notification + call evidence such as mute, speaker or call duration). Opening WhatsApp, old missed-call notifications, or a ringing incoming call do not lock, so you can still answer the call. Message content is never read.
2. **Touch shield** — a full-screen overlay (`SYSTEM_ALERT_WINDOW`) consumes every touch before WhatsApp can receive it.
3. **Auto re-arm** — the shield is removed when the call ends and returns on the next call.

---

## ⚠️ Limitations (honest notes)

- This is a normal, non-root Android app. It **cannot** block system-level controls such as the status bar, notification shade, power button or system settings.
- All touches on the call screen and over other apps are blocked. There is no visible "Disable" button in the notification; nobody can change anything without the PIN.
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

CallGuard does **not** request internet access. Nothing leaves your phone.

---

## ❓ FAQ

**Does CallGuard work on WhatsApp calls?**
Yes. It auto-locks WhatsApp audio and video calls on Android 8.0+.

**Can my child end the call while CallGuard is locked?**
No. The touch shield blocks End call, Minimize, Mute and all other call buttons until the parent unlocks with the secret gesture and PIN.

**How do I stop CallGuard from locking a call?**
Unlock with the secret gesture and your PIN. For the current call, use **Re-lock now** in the notification to lock it again without a PIN.

**Does CallGuard read my WhatsApp messages?**
No. It only reads call notification metadata to detect an active call. No message content, no internet permission.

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
