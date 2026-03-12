# NOREEL — Android App

Block Reels, Shorts & short-form video on Instagram, YouTube, Facebook, TikTok and more.

---

## Project Structure

```
NOREEL-Android/
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── assets/public/          ← Your built React UI lives here
│   │   │   ├── index.html
│   │   │   └── assets/
│   │   ├── java/com/noreel/app/
│   │   │   ├── MainActivity.kt           ← WebView host + JS bridge
│   │   │   ├── accessibility/
│   │   │   │   └── NoReelAccessibilityService.kt  ← Core blocking engine
│   │   │   ├── service/
│   │   │   │   └── NoReelForegroundService.kt     ← Persistent notification
│   │   │   └── receiver/
│   │   │       └── BootReceiver.kt                ← Auto-start on boot
│   │   └── res/
│   │       ├── layout/activity_main.xml
│   │       ├── values/ (colors, strings, styles)
│   │       └── xml/accessibility_service_config.xml
│   └── build.gradle
├── build.gradle
├── settings.gradle
└── gradle.properties
```

---

## How to Build & Run

### Requirements
- **Android Studio** Hedgehog (2023.1.1) or newer — download free at https://developer.android.com/studio
- **Java 17** (bundled with Android Studio)
- **Android SDK 34** (install via Android Studio SDK Manager)

### Step 1 — Open in Android Studio
1. Open Android Studio
2. Click **"Open"** and select the `NOREEL-Android` folder
3. Wait for Gradle sync to complete (2–5 minutes first time)

### Step 2 — Build the APK
**Option A — Debug APK (for testing on your own phone):**
```
Build → Build Bundle(s) / APK(s) → Build APK(s)
```
APK will be at: `app/build/outputs/apk/debug/app-debug.apk`

**Option B — Release APK (for sharing/Play Store):**
```
Build → Generate Signed Bundle / APK → APK → Create new keystore
```
Fill in keystore details, click Finish.

### Step 3 — Install on Your Phone
1. Enable **Developer Options** on your Android phone:
   - Go to Settings → About Phone → tap "Build Number" 7 times
2. Enable **USB Debugging** in Developer Options
3. Connect phone via USB
4. In Android Studio click the green ▶ Run button
   — OR —
   Transfer the APK file to your phone and tap to install (enable "Install from unknown sources" in Settings → Security)

---

## First-Time App Setup (on the phone)

When you open NOREEL for the first time, grant these 3 permissions:

### 1. Accessibility Service (REQUIRED for blocking)
- NOREEL will prompt you → tap "Grant"
- Goes to: Settings → Accessibility → Installed Services → NOREEL
- Toggle **ON**

### 2. Usage Access (for stats)
- Settings → Apps → Special App Access → Usage Access → NOREEL → Allow

### 3. Notification Permission
- Tap Allow when prompted (Android 13+)

---

## How the Blocking Works

1. `NoReelAccessibilityService` runs in the background and monitors all accessibility events from Instagram, YouTube, Facebook, TikTok, Snapchat, LinkedIn, Twitter/X
2. When it detects Reels/Shorts UI elements (by resource ID or content description), it calls `GLOBAL_ACTION_BACK` to navigate away
3. Stats are saved to SharedPreferences and shown in the notification + UI
4. `NoReelForegroundService` keeps a persistent notification so Android doesn't kill the service
5. `BootReceiver` restarts services when the phone reboots

---

## Adding New Apps to Block

Edit `NoReelAccessibilityService.kt`:

```kotlin
private val TARGET_PACKAGES = setOf(
    "com.instagram.android",
    "com.google.android.youtube",
    // Add new package names here
    "com.reddit.frontpage",   // Reddit video feed
)

private val REEL_RESOURCE_IDS = setOf(
    // Add new resource IDs here (find them with Layout Inspector in Android Studio)
    "com.reddit.frontpage:id/video_player_container",
)
```

Use Android Studio's **Layout Inspector** (Tools → Layout Inspector) while the target app is open to find the exact resource IDs.

---

## Updating the UI

The React UI is served from `app/src/main/assets/public/`. To update it:

1. Make changes to your React project
2. Run `npm run build` in the React project
3. Copy the new `dist/` contents into `app/src/main/assets/public/`
4. Rebuild the APK

---

## JavaScript ↔ Android Bridge

The UI can call native Android functions via `window.AndroidBridge`:

```javascript
// Check if accessibility is enabled
window.AndroidBridge.isAccessibilityEnabled()  // returns boolean

// Open Android accessibility settings
window.AndroidBridge.openAccessibilitySettings()

// Get today's blocked count
window.AndroidBridge.getBlockedTodayCount()  // returns number

// Enable/disable protection
window.AndroidBridge.setProtectionEnabled(true)

// Haptic feedback
window.AndroidBridge.vibrate(50)  // milliseconds

// Native toast
window.AndroidBridge.showNativeToast("Protection enabled!")
```

Add these calls in your React components to make the UI truly native.

---

## Package Info
- **Package ID:** `com.noreel.app`
- **Min Android:** 8.0 (API 26)
- **Target Android:** 14 (API 34)
- **No internet required** after installation
- **No analytics, no tracking, fully local**
