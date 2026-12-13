# Reclaim - Blocker & Urge Control (v3.0.0 Release Notes)

**Tag:** `v3.0.0`  
**Release Title:** `Reclaim v3.0.0 - Cross-Platform Hardening: Windows Desktop Shield, TeraBox Blocker, Surgical Telegram Layer & 3-Day Cooldown`  
**Target Branch:** `main`  

---

## What's New in v3.0.0

### 1. Windows Desktop Shield (`windows_shield/`)
- **Multi-Browser & WebView Watchdog:** Real-time tab and search interception across Chrome, Microsoft Edge, Brave, Firefox, Opera, Opera GX, Vivaldi, Arc, Tor, Waterfox, LibreWolf, and Edge WebView2.
- **Hosts & Family DNS Hardening:** System-level `hosts` blocking for 11,920+ adult and mirror domains plus CleanBrowsing Family Filter DNS enforcement.
- **Boot & Logon Persistence with Mutual Watchdog:** Runs automatically at Windows startup and logon with self-healing watchdog protection that resurrects stopped processes and repairs altered hosts or scheduled tasks.

### 2. 3-Day International UTC Uninstall Cooldown (`uninstall_guard.py`)
- **Clock-Tamper Proof:** Uninstalling the Windows Desktop Shield requires a mandatory 72-hour cooldown verified against international UTC time servers (NTP with HTTPS Date fallback), completely independent of the Windows system clock.
- **Offline & Tamper Protection:** Refuses to start or complete offline, protects state with a machine-bound HMAC-SHA256 signature in both hidden file storage and Windows Registry, and allows cancelling a pending uninstall at any time.

### 3. TeraBox App, Website & Redirection Blocker
- **Android & Windows App Lockout:** Permanently blocks TeraBox/DuBox apps (`com.dubox.drive` and variants on Android; `TeraBox.exe` / `DuBox.exe` desktop and tray processes on Windows) so they cannot be opened or unblocked during urges.
- **Mirror & Redirect Interception:** Blocks TeraBox domains, mirrors (`1024tera`, `nephobox`, `mirrobox`, `momerybox`, `freeterabox`, `4funbox`, `tibibox`), URL-encoded redirect wrappers, and in-app WebView/chooser prompts across `assets/listofsitetoblock.md` and `windows_shield/domains.txt`.

### 4. Surgical Telegram Adult Channel & Redirect Layer
- **Non-Destructive Protection:** Leaves Telegram apps (`org.telegram.messenger`, Telegram X, Nekogram, AyuGram, Windows Telegram Desktop/Unigram) and `web.telegram.org` accessible for normal chats.
- **Channel, Bot & Private-Invite Filtering:** Automatically backs out (`GLOBAL_ACTION_BACK` on Android with a "Return to Safe Chats" overlay, `Esc` on Windows Telegram Desktop, and tab-close on `t.me` / `Telegram Web`) when opening adult channels, explicit bots, Mini Apps, or `t.me/+` / `joinchat` private redirect funnels.

### 5. Zero-Latency Android Anti-Tamper Overhaul
- **0ms Touch-Blocking Overlay:** Pre-warms and attaches the security lockout overlay synchronously before Binder IPC calls so fast taps cannot reach Reclaim's Accessibility toggle or confirmation dialog.
- **Surgical Settings Protection:** Intercepts clicks specifically on Reclaim inside the Accessibility list while leaving Accessibility settings for other apps completely usable.

### 6. Open-Source Readiness & Documentation
- Added [LICENSE](LICENSE) (MIT License), expanded [CONTRIBUTING.md](CONTRIBUTING.md) with branching/PR/testing guidelines for Android and Windows, and added `.github/` templates for Bug Reports, Bypass Reports, Feature Requests, and Pull Requests.
- Updated [README.md](README.md) with separate Android and Windows feature summaries and installation guides.

---

## Downloads & Assets
- `app-release.apk` (Android v3.0.0 release build)
- `windows_shield/` (Windows Desktop Shield scripts & one-click installer)
- Source code (zip, tar.gz)

---

**Full Changelog**: https://github.com/md4n4s28/reclaim/compare/v2.1.0...v3.0.0
