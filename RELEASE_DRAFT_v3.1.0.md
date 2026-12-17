# Reclaim - Blocker & Urge Control (v3.1.0 Release Notes)

**Tag:** `v3.1.0`  
**Release Title:** `Reclaim v3.1.0 - Smart Widgets Suite, Accessibility Auto-Restore & Cross-Platform Hardening`  
**Target Branch:** `main`  

---

## What's New in v3.1.0

### 1. Redesigned & Expanded Home Screen Widgets
- **Fixed Live Streak Calculation (`WidgetDataHelper.kt`):** Home screen widgets now compute live streak days and `HHh MMm` elapsed time directly from `streakStartTime` (matching the in-app timer) with a RemoteViews-safe custom gradient progress bar and live shield status badge.
- **4 Discreet Android Home Screen Widgets:**
  - **Daily Focus Streak (2x2):** Live streak counter, elapsed clock, milestone progress bar, shield status pill, and daily quote.
  - **Focus Command Center (4x2):** Live streak, shield status, defense counters, and 1-tap shortcuts to **Reset Wave**, **Breathe**, and **Reflect**.
  - **Shield & Quick SOS Bar (3x1):** Minimalist status row with an instant **SOS** Emergency Mode shortcut.
  - **Weekly Momentum (4x2):** 7-day consistency dot strip, Time Saved, Urges Won, and goal progress bar.
- **PIN-Safe Deep-Link Routing:** Tapping widget action buttons opens the target screen directly on launch or resume while respecting PIN lock security.

### 2. Accessibility Auto-Restore & Shield Recovery (`AccessibilityAutoRestore.kt`)
- **Automatic Restore (ADB `WRITE_SECURE_SETTINGS`):** Automatically re-enables `ReclaimAccessibilityService` on app startup, resume, boot, and package replacement (`MY_PACKAGE_REPLACED`) when `WRITE_SECURE_SETTINGS` is granted.
- **Offline Shield Alerts & Highlighted Deep-Link:** Posts a recovery notification and dashboard banner when Accessibility is paused, jumping straight to Reclaim inside Android Accessibility Settings.

### 3. Windows Desktop Shield (`windows_shield/`), TeraBox & Telegram Protection
- **Windows Desktop Shield:** Real-time browser/WebView watchdog, 11,920+ hosts domains, CleanBrowsing Family DNS, boot/logon mutual watchdog, and a 3-day international UTC clock uninstall cooldown (`uninstall_guard.py`).
- **TeraBox Blocker:** Permanently blocks TeraBox/DuBox apps, mirror domains, and redirection links across Android and Windows.
- **Surgical Telegram Layer:** Exits adult channels, bots, Mini Apps, and `t.me/+` / `joinchat` private redirect funnels on Android and Windows while keeping Telegram and safe chats open.

---

## Downloads & Assets
- `app-release.apk` (Android v3.1.0 release build)
- `windows_shield/` (Windows Desktop Shield scripts & one-click installer)
- Source code (zip, tar.gz)

---

**Full Changelog**: https://github.com/md4n4s28/reclaim/compare/v3.0.0...v3.1.0
