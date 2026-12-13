# Reclaim Desktop Shield for Windows

A lightweight, multi-layered anti-relapse and content restriction engine designed specifically for Windows laptops and PCs. 

Built with the same philosophy as the mobile Reclaim application: **zero telemetry, 100% on-device enforcement, ultra-low CPU footprint, and deep anti-tamper resilience**.

---

## Key Capabilities

1. **Multi-Browser & WebView Real-Time Interception:**
   - Actively monitors open tabs and windows across **Google Chrome, Microsoft Edge, Brave, Mozilla Firefox, Opera, Opera GX, Vivaldi, Arc, Tor, Waterfox, LibreWolf, and Edge WebView2**.
   - Inspects page titles and search queries (Google, Bing, DuckDuckGo, Reddit, etc.) against comprehensive regex word-boundary and redirect patterns.
   - Instantly transmits `Ctrl+W` / `WM_CLOSE` to terminate the offending tab or window before content finishes loading.

2. **TeraBox App, Website & Redirection Blocker:**
   - Terminates TeraBox/DuBox/Nephobox desktop executables and background/tray processes immediately.
   - Blocks TeraBox official domains, mirror domains (`1024tera`, `nephobox`, `mirrobox`, `momerybox`, `freeterabox`, `4funbox`, `tibibox`), and redirection/share-link domains (`teraboxlink`, `teraboxurl`, `terasharelink`, `terafileshare`, `teradl`, etc.) in both `hosts` and browser tab titles.

3. **Surgical Telegram Channel & Private-Invite Redirect Layer:**
   - Leaves **Telegram Desktop, Unigram, Kotatogram, AyuGram, 64Gram, `web.telegram.org`, and safe chats/channels completely open**.
   - Detects adult channels, explicit bots, and suspicious private-invite redirect funnels (`t.me/+`, `t.me/joinchat`, backup/VIP/leak/TeraBox hubs) in Telegram Desktop titles (exiting the channel cleanly with `Esc`) and in browser tabs (`t.me` / `Telegram Web`, closing only the flagged tab).

4. **System-Level Hosts File Hardening:**
   - Injects **11,900+ verified explicit and TeraBox domains** into `C:\Windows\System32\drivers\etc\hosts` mapped to `0.0.0.0`.
   - Prevents any browser, background process, webview, or incognito window from establishing TCP/UDP connections to these domains.
   - Sets Windows file protection attributes (`attrib +r +h`) so the file cannot be easily edited or deleted.

5. **CleanBrowsing Family Filter DNS Enforcement:**
   - Automatically sets network adapter DNS to CleanBrowsing Family Filter (`185.228.168.168` and `185.228.169.168`).
   - Enforces search engine SafeSearch and network-level content sanitization across all Wi-Fi and Ethernet connections.

6. **Self-Healing Dual Watchdog (Anti-Kill):**
   - **Mutual Watchdog Architecture:** `reclaim_shield.py` (the active window scanner) and `reclaim_guardian.py` (the watchdog supervisor) continuously monitor each other. If either process is terminated in Task Manager, the other process resurrects it within 200-500 milliseconds.
   - Runs silently in the background (`pythonw.exe`) with no console window, no taskbar button, and zero clutter.

7. **Automatic Boot & Logon Persistence:**
   - Configured via Windows Task Scheduler (`schtasks`) to start automatically on system boot (`ONSTART`) under `NT AUTHORITY\SYSTEM` with highest privileges (`HIGHEST`).
   - Also automatically starts upon user logon (`ONLOGON`).

---

## Installation (One-Click)

1. Open the `windows_shield` folder.
2. Right-click **`install_shield.bat`** and select **"Run as administrator"** (re-run this whenever updating scripts/domains so running background processes restart with the latest rules).
3. The installer will:
   - Stop any older running Shield/Guardian processes and copy updated components to `C:\ProgramData\ReclaimShield\`.
   - Apply the 11,900+ domain hosts blocklist.
   - Configure CleanBrowsing Family DNS on your network adapters.
   - Register the Windows Scheduled Tasks for boot and logon.
   - Launch the background shield and guardian processes immediately.

*Protection is active immediately upon installation. No PC restart is required.*

---

## File Overview

- **`install_shield.bat`**: Elevated setup/upgrade installer that stops older instances, configures tasks, DNS, and hosts file.
- **`reclaim_shield.py`**: Real-time browser, WebView, TeraBox app, and Telegram channel watchdog.
- **`reclaim_guardian.py`**: Mutual watchdog supervisor that protects and resurrects the shield.
- **`apply_hosts.py`**: Generates and applies the 11,900+ domain blocklist to the Windows hosts file.
- **`domains.txt`**: Curated list of 11,900+ explicit and TeraBox/mirror domains.
- **`enforce_dns.ps1`**: PowerShell script enforcing CleanBrowsing Family DNS.
- **`uninstall_guard.py`**: 3-day international UTC clock cooldown enforcer with HMAC tamper protection.
- **`uninstall_shield.bat`**: Launches the elevated 3-day cooldown uninstaller (`uninstall_guard.py`).

---

## Uninstallation (3-Day International Clock Cooldown)

Uninstalling Reclaim Desktop Shield is protected by a mandatory **72-hour (3-day) cooldown** anchored to **international UTC time** (via NTP / HTTPS time servers, completely independent of the Windows system clock):

1. Right-click **`uninstall_shield.bat`** and select **"Run as administrator"**.
2. Type `YES` to start the 3-day cooldown. Protection remains fully active during the cooldown period, and `reclaim_guardian.py` protects the hosts blocklist and scheduled tasks.
3. Changing the Windows date/time or disconnecting from the internet will not bypass or advance the timer. Tampering with the signed cooldown state resets the cooldown.
4. Once 72 real international hours have passed, run **`uninstall_shield.bat`** again and type `UNINSTALL` to stop the background processes, remove the scheduled tasks, reset DNS to automatic (DHCP), and clear the hosts blocklist. You can also enter `C` at any point during the cooldown to cancel the pending uninstall and stay protected.
