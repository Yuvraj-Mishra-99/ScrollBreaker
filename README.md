# ScrollBreaker

**A 15-minute circuit breaker for Instagram doomscrolling.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Material 3](https://img.shields.io/badge/Material-3-6750A4?logo=materialdesign&logoColor=white)](https://m3.material.io/)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-26%20(Android%208.0%2B)-3DDC84?logo=android&logoColor=white)](#requirements)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-35-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/15)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

---

## Download & Install

[![Download Latest APK](https://img.shields.io/badge/Download%20APK-Latest%20Release-B8F28C?logo=android&logoColor=black)](https://github.com/Yuvraj-Mishra-99/ScrollBreaker/releases/latest)

Grab the latest APK from the [Releases page](https://github.com/Yuvraj-Mishra-99/ScrollBreaker/releases/latest),
sideload it, then grant the three required permissions. Full steps: [Install on a phone](#install-on-a-phone).

---

## The Problem

Daily app limits are easy to rationalize away: you hit the cap once, tap "ignore for today",
and the whole system collapses. They also miss how doomscrolling actually works - it happens
in loops. Open Instagram, scroll, close, reopen two minutes later.

## The Solution

ScrollBreaker enforces a **continuous-sitting** rule instead of a daily budget:

> **15 minutes in a row on Instagram → a 15-minute full-screen lock.**

The lock covers Instagram, consumes back presses, and lifts automatically at `0:00`. Leave
Instagram for 3 minutes and the sitting resets; come back sooner and it resumes. The result
is a rolling cooldown that interrupts the loop at the moment it is happening, without a
"five more minutes" button to negotiate with.

---

## Core Features

- **Continuous session tracking** for `com.instagram.android`, with an automatic reset
  after 3 minutes away.
- **Full-screen, un-dismissible lock overlay** with a live countdown, drawn over Instagram
  through `WindowManager`; back is swallowed and the window is focusable/touch-modal.
- **"Why did I open this?" prompt** (toggle, on by default) with three quick answers -
  Check a DM, Post something, Just bored - logged locally in Room and summarized in a
  Today's Intent Breakdown card.
- **Dark home-screen widget** showing today's Instagram time plus the live `Active` session
  or `Locked` cooldown; tapping it opens the dashboard.
- **Daily total usage and pickup count** on a dark, minimal dashboard, plus the current
  sitting or active cooldown timer.
- **Opportunity Cost Card** that converts today's Instagram minutes into book pages unread,
  Reels scrolled, and 25-minute focus blocks.
- **Security & anti-bypass hardening**:
  - `SystemClock.elapsedRealtime()` + boot-count tracking, so changing the system clock
    cannot shorten a sitting or a lock.
  - `filterTouchesWhenObscured` and Android 14+ accessibility-data-sensitive roots to resist
    tapjacking and automation.
  - Least-privilege `AccessibilityService` scoped to Instagram, with
    `canRetrieveWindowContent="false"`.
  - `RECEIVE_BOOT_COMPLETED` lock persistence: an active cooldown is re-based after reboot
    and never shortened.
  - Internal components use `android:exported="false"`; the boot receiver still receives
    protected system broadcasts.
- **Private by design**: no account, no server, no internet permission, no analytics.
  Usage, intent answers and settings stay in Room/DataStore on the device.

---

## Tech Stack & Architecture

**Tech stack**

- Kotlin 2.0, Coroutines & Flow
- Jetpack Compose + Material 3 (dark-first)
- Room (daily aggregates, cooldown ledger, intent log) and Preferences DataStore
- `UsageStatsManager`, `AccessibilityService`, `WindowManager` overlay, AppWidgetProvider
- Manual dependency injection, Gradle 8.10.2, AGP 8.7.3

**Architecture**: MVVM at the UI edge with Clean Architecture in the middle.

```
UsageStatsManager
      │ usage events
      ▼
InstagramUsageTracker ──▶ StatsRepository (Room: daily total, pickups)
      │
      ▼
TrackInstagramSessionUseCase ◀── SessionStateRepository (DataStore, monotonic)
      │ 15 continuous minutes
      ▼
LockRepository (Room, monotonic deadline) ──▶ LockOverlayService
                                                │
AccessibilityService ── Instagram window ───────┤
                                                ▼
                                     Compose lock overlay
                                                │ countdown hits 0
                                                ▼
                                          lock COMPLETED
```

- `domain/` holds pure models, policy (`BreakerPolicy`, `LockTiming`), repository
  contracts, and use cases.
- `data/` implements Room, DataStore, UsageStats, and platform signals.
- `service/` owns the monitor loop, overlay host, accessibility service, and boot restore.
- `ui/` contains the Compose dashboard, setup walkthrough, and lock screen.

---

## Project Structure

```
ScrollBreaker/
├─ gradle/libs.versions.toml          Pinned AGP / Kotlin / KSP / AndroidX
├─ gradlew, gradlew.bat              Gradle 8.10.2 wrapper
└─ app/src/main/
   ├─ AndroidManifest.xml
   ├─ res/xml/accessibility_service_config.xml
   └─ java/com/scrollbreaker/app/
      ├─ core/                      Time (wall + monotonic), permissions, formatters
      ├─ domain/
      │  ├─ model/                  Settings, session, lock, stats models
      │  ├─ policy/                 BreakerPolicy, LockTiming
      │  ├─ repository/             Contracts
      │  └─ usecase/                Session tracking, reconcile, dashboard insights
      ├─ data/
      │  ├─ local/                  Room v4 entities/DAOs/DB, DataStore keys
      │  ├─ repository/             Room + DataStore implementations
      │  └─ platform/               UsageStats tracker, foreground signal
      ├─ service/                   Monitor, lock overlay, accessibility, boot, notifications
      ├─ widget/                    Home-screen AppWidgetProvider + RemoteViews renderer
      ├─ ui/                        Theme, dashboard, setup, lock, intent prompt, components
      ├─ MainActivity.kt
      └─ ScrollBreakerApp.kt
```

---

## Requirements

- Android Studio Ladybug (2024.2) or newer, **JDK 17**
- Android SDK 35 (Platform 35, Build-Tools 35.0.0, Platform-Tools)
- A physical Android 8.0+ phone with Instagram installed for real testing
- The step/breathing challenges are not part of this build - the lock lifts on its own

---

## How to Build & Install

### Clone & build

```bash
git clone https://github.com/Yuvraj-Mishra-99/ScrollBreaker.git
cd ScrollBreaker

# macOS / Linux
./gradlew assembleDebug
# Windows PowerShell
.\gradlew.bat assembleDebug
```

If Gradle cannot find the Android SDK, create `local.properties` in the project root:

```properties
sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
```

### APK output

```
app/build/outputs/apk/debug/app-debug.apk
```

### Install on a phone

1. Transfer `app-debug.apk` to the phone (USB, Drive, etc.) or use `adb install -r app-debug.apk`.
2. Tap the APK in your file manager. If prompted, allow **"Install unknown apps"** for that
   file manager or browser.
3. If Play Protect warns, choose **Install anyway** - this is an unsigned-for-Play sideload.
4. **Android 13+ / 14+:** if Accessibility or other sensitive toggles are greyed out, open
   **Settings → Apps → ScrollBreaker → ⋮ → Allow restricted settings**, then try again.

### Required permissions

| Permission | Why | Required? |
|---|---|---|
| **Usage access** | Measures Instagram foreground time | Yes |
| **Display over other apps** | Draws the lock overlay | Yes |
| **Accessibility service** | Detects Instagram opening instantly | Yes |
| **Battery optimization → Unrestricted** | Keeps the monitor alive | Recommended |
| **Notifications** | Ongoing monitor and lock notices | Recommended |

The in-app **Protection setup** screen links directly to each setting.
(Physical activity is no longer needed - the step unlock was removed.)

---

## Roadmap / Future Ideas

- Optional custom time limits (per-sitting and per-day)
- Multi-app support for other infinite-scroll feeds
- Weekly trend insights and a CSV export of local usage

---

## License

MIT - see [LICENSE](LICENSE).
