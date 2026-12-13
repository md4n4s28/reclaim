# Contributing to Reclaim

Thank you for contributing to **Reclaim - Blocker & Urge Control**. Reclaim is an open-source digital discipline and recovery project spanning an **Android app** (Flutter + Kotlin) and a **Windows Desktop Shield** (Python + PowerShell).

Contributions from everyone are welcome: bug reports, bypass/loophole reports, blocklist updates, UI improvements, documentation, and new features.

---

## Code of Conduct

Please keep discussions constructive, respectful, and privacy-conscious. Reclaim is built for individuals working to overcome compulsive digital habits. Always prioritize user privacy, zero telemetry, and helpful engineering.

---

## Ways to Contribute

1. **Report a Bug:**
   - Check existing GitHub Issues first to avoid duplicates.
   - Open an issue using the **Bug Report** template.
   - Include platform (Android or Windows Shield), OS/device details, exact reproduction steps, expected vs. actual behavior, and relevant logs (if safe to share).

2. **Report a Bypass or Loophole:**
   - Use the **Bypass / Loophole Report** template if you find a way to disable protection, open blocked content through an unsupported browser/app, or skip the cooldown timer.
   - Describe the exact app, URL pattern, or redirect flow so maintainers can patch it cleanly.

3. **Request a Feature:**
   - Open an issue using the **Feature Request** template explaining the problem, proposed solution, and whether it applies to Android, Windows Shield, or both.

4. **Contribute Code or Blocklist Updates:**
   - Android UI and state management (`lib/`)
   - Native Android Accessibility, Device Admin, and Widget services (`android/`)
   - Windows Desktop Shield watchdogs, cooldown guard, and scripts (`windows_shield/`)
   - Domain blocklists (`assets/listofsitetoblock.md` and `windows_shield/domains.txt`) with zero false positives on educational, news, or medical sites.

---

## Development Setup

### Android App (Flutter + Kotlin)
- **Prerequisites:** Flutter SDK (`>= 3.0.0`), Android SDK (API 34 / Android 14), and a physical Android device for testing Accessibility overlays and Device Admin.
- **Setup:**
  ```bash
  git clone https://github.com/<your-username>/reclaim.git
  cd reclaim
  flutter pub get
  flutter run
  ```

### Windows Desktop Shield (Python + PowerShell)
- **Prerequisites:** Windows 10/11, Python 3.x, and `psutil`:
  ```powershell
  pip install psutil
  ```
- **Verify syntax and unit checks:**
  ```powershell
  python -m py_compile windows_shield\reclaim_shield.py windows_shield\reclaim_guardian.py windows_shield\apply_hosts.py windows_shield\uninstall_guard.py
  ```

---

## Git Branching & Pull Request Workflow

1. **Fork the repository** on GitHub and clone your fork locally:
   ```bash
   git clone https://github.com/<your-username>/reclaim.git
   cd reclaim
   git remote add upstream https://github.com/md4n4s28/reclaim.git
   ```

2. **Sync with `main` before starting new work:**
   ```bash
   git checkout main
   git pull upstream main
   ```

3. **Create a descriptive branch** using one of these prefixes:
   - `feat/<short-name>` - new feature (for example `feat/telegram-channel-layer`)
   - `fix/<short-name>` - bug fix or bypass patch (for example `fix/terabox-redirect-loop`)
   - `blocklist/<short-name>` - domain/app blocklist additions
   - `docs/<short-name>` - documentation updates
   - `chore/<short-name>` - maintenance, cleanup, or tooling

   ```bash
   git checkout -b fix/your-branch-name
   ```

4. **Make focused commits** with clear, conventional commit messages:
   ```bash
   git add <files>
   git commit -m "fix(android): block redirect links for example app"
   ```
   Common scopes: `android`, `flutter`, `windows`, `blocklist`, `docs`.

5. **Run verification checks before pushing:**
   - For Flutter/Android changes: run `flutter analyze` and test on a physical Android device when touching `ReclaimAccessibilityService.kt` or `MainActivity.kt`.
   - For Windows Shield changes: run `py_compile` on modified `.py` files and verify `install_shield.bat` / `uninstall_guard.py` behavior.
   - Keep both `assets/listofsitetoblock.md` and `windows_shield/domains.txt` in sync when adding new blocked domains.

6. **Push your branch and open a Pull Request** targeting `main`:
   ```bash
   git push -u origin fix/your-branch-name
   ```
   Fill out the Pull Request template completely and attach screenshots if UI changes were made.

---

## License

By contributing to Reclaim, you agree that your contributions will be licensed under the [MIT License](LICENSE).
