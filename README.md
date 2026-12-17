<h1 align="center">Reclaim - Blocker & Urge Control</h1>

<p align="center">
  <strong>Client-Side Digital Self-Discipline, Focus Enforcement & Habit Recovery Suite for Android and Windows</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v3.1.0-emerald?style=for-the-badge&logo=android" alt="Version 3.1.0" />
  <img src="https://img.shields.io/badge/Platform-Android_%26_Windows-blue?style=for-the-badge" alt="Android and Windows" />
  <img src="https://img.shields.io/badge/Flutter-3.x-blue?style=for-the-badge&logo=flutter" alt="Flutter" />
  <img src="https://img.shields.io/badge/Contributions-Open_to_All-brightgreen?style=for-the-badge&logo=github" alt="Contributions Open to All" />
  <img src="https://img.shields.io/badge/Privacy-100%25_On--Device-success?style=for-the-badge&logo=shield" alt="Privacy First" />
  <img src="https://img.shields.io/badge/License-MIT-lightgrey?style=for-the-badge" alt="License" />
</p>

---

## Overview

**Reclaim** is an all-in-one digital discipline, distraction blocking, and urge recovery solution available for both **Android smartphones** and **Windows laptops/PCs**. Engineered for individuals working to overcome compulsive browsing and impulsive habits, Reclaim combines calm recovery tools with strong, tamper-resistant blocking layers across browsers, apps, and private redirect links.

Everything runs 100% locally on your device with zero analytics, zero tracking, and zero external data collection.

---

## Android App Features

- **Real-Time Browser & Search Blocking:** Instantly blocks 11,900+ explicit websites and adult search queries across Chrome, Brave, Edge, Firefox, Samsung Internet, Opera, DuckDuckGo, and in-app browsers.
- **TeraBox App, Website & Redirection Blocker:** Permanently locks TeraBox/DuBox apps and blocks TeraBox websites, mirror domains (`1024tera`, `nephobox`, `mirrobox`, `momerybox`, `freeterabox`, `4funbox`), and redirection links.
- **Surgical Telegram Channel & Redirect Layer:** Keeps the Telegram app and your normal chats usable while automatically backing out of adult channels, explicit bots, Mini Apps, and suspicious private-invite redirect funnels (`t.me/+`, `t.me/joinchat`).
- **Custom App & Website Blocker:** Block any installed app or custom website permanently or on a timed schedule.
- **Anti-Tamper Protection & 4-Digit Security PIN:** Dedicated circular PIN keypad and instant lockout on Reclaim's own system settings while leaving other apps' Accessibility permissions accessible.
- **Urge Surfing & Emergency Mode:** Live craving countdown timer, dual-layer wave visualizer, and 5-4-3-2-1 sensory grounding exercises.
- **Guided Breathwork Protocols:** Interactive 4-7-8 Relaxing Breath, 4-4-4-4 Box Breathing, and 5-5 Coherent Respiration sessions.
- **Recovery Journal, Progress & Home Widget:** Offline mood and reflection journal, streak calendar, daily defense stats, and a discrete Android Home Screen streak widget.

---

## Windows Desktop Shield Features

Located in the [`windows_shield`](windows_shield/) folder, the Windows Desktop Shield brings system-wide protection to Windows 10 and 11 laptops and PCs:

- **Multi-Browser & WebView Monitoring:** Actively scans open tabs and searches across Chrome, Microsoft Edge, Brave, Firefox, Opera, Opera GX, Vivaldi, Arc, Tor, Waterfox, LibreWolf, and Edge WebView2, closing adult tabs immediately.
- **TeraBox Desktop, Web & Redirect Blocking:** Terminates TeraBox/DuBox desktop apps and background processes while blocking official, mirror, and share-redirect domains.
- **Surgical Telegram Desktop & Web Layer:** Leaves Telegram Desktop (`Telegram.exe`, `Unigram.exe`, `AyuGram.exe`, etc.) and `web.telegram.org` open for normal conversations, while exiting adult channels, bots, and `t.me/+` private redirect funnels automatically.
- **System-Level Hosts & Family DNS Filtering:** Blocks 11,920+ domains system-wide via the Windows `hosts` file and enforces CleanBrowsing Family Filter DNS across active network adapters.
- **Auto-Run on Boot & Mutual Watchdog:** Starts automatically on Windows boot and user logon, with a self-healing dual watchdog that restarts the shield if stopped and restores the hosts list or scheduled tasks if removed.
- **3-Day International Clock Uninstall Cooldown:** Requires a mandatory 72-hour cooldown verified against international UTC time servers before uninstallation can complete. Changing the Windows clock, going offline, or editing cooldown files cannot bypass the timer.

---

## Screenshots Showcase

| 01_home_dashboard.png | 01_home_dashboard_2.png | 02_pin_lock_screen.jpeg |
| :---: | :---: | :---: |
| <img src="screenshorts/01_home_dashboard.png" width="230" alt="01_home_dashboard" /> | <img src="screenshorts/01_home_dashboard_2.png" width="230" alt="01_home_dashboard_2" /> | <img src="screenshorts/02_pin_lock_screen.jpeg" width="230" alt="02_pin_lock_screen" /> |

| 03_journal.png | 03_journal_2.jpeg | 04_journey_progress.png |
| :---: | :---: | :---: |
| <img src="screenshorts/03_journal.png" width="230" alt="03_journal" /> | <img src="screenshorts/03_journal_2.jpeg" width="230" alt="03_journal_2" /> | <img src="screenshorts/04_journey_progress.png" width="230" alt="04_journey_progress" /> |

| 05_Blocking_protection.png | 06_breathing_protocols.png | 07_Custom_app_&_web_blocker.png |
| :---: | :---: | :---: |
| <img src="screenshorts/05_Blocking_protection.png" width="230" alt="05_Blocking_protection" /> | <img src="screenshorts/06_breathing_protocols.png" width="230" alt="06_breathing_protocols" /> | <img src="screenshorts/07_Custom_app_&_web_blocker.png" width="230" alt="07_Custom_app_&_web_blocker" /> |

| 08_settings_overview.png | 09_settings_about.png | 10_emergency_mode.png |
| :---: | :---: | :---: |
| <img src="screenshorts/08_settings_overview.png" width="230" alt="08_settings_overview" /> | <img src="screenshorts/09_settings_about.png" width="230" alt="09_settings_about" /> | <img src="screenshorts/10_emergency_mode.png" width="230" alt="10_emergency_mode" /> |

---

## Android App Installation

### Option A: Install Pre-Built APK
1. Download the latest `app-release.apk` from the **Releases** page on GitHub.
2. Open the downloaded APK on your Android phone and allow **Install from unknown sources** if prompted.
3. Launch **Reclaim** and follow the onboarding screens to enable:
   - **Accessibility Service** (for browser, TeraBox, Telegram channel, and anti-tamper protection)
   - **Usage Stats Access** (for screen time and app restriction monitoring)
   - **Device Administrator** (optional, to prevent impulsive uninstallation)
   - **Private DNS** (`family-filter-dns.cleanbrowsing.org`, optional network-level filtering)

### Option B: Build from Source

#### Prerequisites
- Flutter SDK (`>= 3.0.0`)
- Android SDK (API 34 / Android 14)
- A physical Android device connected via USB or wireless debugging

#### Build & Run Steps
1. **Clone the repository:**
   ```bash
   git clone https://github.com/md4n4s28/reclaim.git
   cd reclaim
   ```

2. **Fetch dependencies:**
   ```bash
   flutter pub get
   ```

3. **Run on your connected Android device (or build a release APK):**
   ```bash
   flutter run
   ```
   Or build an installable APK:
   ```bash
   flutter build apk --release
   ```

---

## Windows Desktop Shield Installation

### Prerequisites
- Windows 10 or Windows 11 with Administrator access
- Python 3.x installed and added to `PATH`
- `psutil` package installed:
  ```powershell
  pip install psutil
  ```

### Install or Update the Windows Blocker
1. Open the [`windows_shield`](windows_shield/) folder inside the repository.
2. Right-click **`install_shield.bat`** and select **Run as administrator**.
3. Wait for the setup window to finish. It will automatically:
   - Stop any older running Shield/Guardian instances and copy the latest files to `C:\ProgramData\ReclaimShield\`.
   - Apply the 11,920+ domain blocklist to the Windows `hosts` file.
   - Configure CleanBrowsing Family DNS on active network adapters.
   - Register Windows Task Scheduler entries (`ReclaimShield_Boot` and `ReclaimShield_Logon`) so protection starts automatically on boot and logon.
   - Start the background blocker and guardian processes immediately (no reboot required).

### Uninstalling the Windows Blocker (3-Day Cooldown)
1. Right-click **`windows_shield\uninstall_shield.bat`** and select **Run as administrator**.
2. Type `YES` to begin the mandatory **3-day (72-hour)** international UTC clock cooldown. Protection stays active during this window.
3. After 72 real hours have passed, run **`uninstall_shield.bat`** as administrator again and type `UNINSTALL` to stop the services, remove scheduled tasks, restore the `hosts` file, and reset DNS to automatic. You can enter `C` at any time during the wait to cancel the uninstall request.

For additional details, see [windows_shield/README_WINDOWS.md](windows_shield/README_WINDOWS.md).

---

## Contribution - Open to All

Contributions are warmly welcomed and open to everyone. Whether you are a beginner exploring open-source, an Android/Kotlin specialist, a Flutter developer, a Python/Windows developer, or someone with UX and design ideas, your contribution matters.

### Ways you can contribute:
- **Report Bugs & Bypasses:** Use the GitHub Issue templates (Bug Report, Bypass/Loophole Report, or Feature Request) for Android and Windows Shield issues.
- **Submit Code or Blocklists:** Fork the repo, create a branch (`feat/...`, `fix/...`, `blocklist/...`, `docs/...`), and open a Pull Request against `main`.
- **Enhance UI/UX:** Refine animations, improve accessibility contrast, or design new widgets.
- **Curate Blocklists:** Submit pull requests to expand `assets/listofsitetoblock.md` and `windows_shield/domains.txt` with zero false positives.
- **Translations & Documentation:** Translate the app or improve setup documentation.

Check out [CONTRIBUTING.md](CONTRIBUTING.md) for the full branching, commit convention, setup, and Pull Request workflow.

---

## Privacy & Security Policy

- **Zero Network Telemetry:** No user browsing history, journal entries, or personal data ever leaves your device.
- **Offline Journaling:** All reflections and streak timestamps are stored exclusively in local device storage.
- **Auditable Source:** All Android, Flutter, and Windows Shield source code is open for review.

---

## License & Author

Created and maintained by [**@md4n4s28**](https://github.com/md4n4s28).  
Distributed under the MIT License. See [LICENSE](LICENSE) for more information.
