"""
Reclaim Desktop Guardian - Anti-Kill Mutual Watchdog
Monitors the Reclaim Shield process. If terminated or killed, resurrects it within milliseconds.
"""

import os
import sys
import time
import subprocess
import psutil

CREATE_NO_WINDOW = 0x08000000

def is_shield_running() -> bool:
    current_pid = os.getpid()
    for p in psutil.process_iter(['pid', 'name', 'cmdline']):
        try:
            if p.info['pid'] == current_pid:
                continue
            cmdline = p.info.get('cmdline') or []
            cmd_str = ' '.join(cmdline).lower()
            if 'reclaim_shield.py' in cmd_str:
                return True
        except (psutil.NoSuchProcess, psutil.AccessDenied):
            continue
    return False

def resurrect_shield():
    script_dir = os.path.dirname(os.path.abspath(__file__))
    shield_script = os.path.join(script_dir, 'reclaim_shield.py')
    if os.path.exists(shield_script):
        try:
            # Try running with pythonw first (invisible window)
            subprocess.Popen(['pythonw', shield_script], creationflags=CREATE_NO_WINDOW)
        except Exception:
            try:
                subprocess.Popen(['python', shield_script], creationflags=CREATE_NO_WINDOW)
            except Exception:
                pass

HOSTS_PATH = r"C:\Windows\System32\drivers\etc\hosts"
HOSTS_MARKER = "# === BEGIN RECLAIM SHIELD BLOCKLIST ==="


def ensure_hosts_integrity():
    """Re-applies hosts blocklist if manually cleared outside the 72h uninstall flow."""
    try:
        if os.path.exists(HOSTS_PATH):
            with open(HOSTS_PATH, "r", encoding="utf-8", errors="ignore") as f:
                content = f.read()
            if HOSTS_MARKER not in content:
                script_dir = os.path.dirname(os.path.abspath(__file__))
                apply_script = os.path.join(script_dir, "apply_hosts.py")
                if os.path.exists(apply_script):
                    subprocess.run(
                        ["python", apply_script],
                        creationflags=CREATE_NO_WINDOW,
                        capture_output=True,
                        check=False,
                    )
    except Exception:
        pass


def ensure_scheduled_tasks():
    """Re-registers boot/logon tasks if manually removed without completing cooldown."""
    try:
        script_dir = os.path.dirname(os.path.abspath(__file__))
        guardian_path = os.path.join(script_dir, "reclaim_guardian.py")
        shield_path = os.path.join(script_dir, "reclaim_shield.py")

        boot_chk = subprocess.run(
            ["schtasks", "/query", "/tn", "ReclaimShield_Boot"],
            creationflags=CREATE_NO_WINDOW,
            capture_output=True,
            check=False,
        )
        if boot_chk.returncode != 0 and os.path.exists(guardian_path):
            subprocess.run(
                [
                    "schtasks", "/create", "/tn", "ReclaimShield_Boot",
                    "/tr", f'pythonw.exe "{guardian_path}"',
                    "/sc", "ONSTART", "/ru", "SYSTEM", "/rl", "HIGHEST", "/f",
                ],
                creationflags=CREATE_NO_WINDOW,
                capture_output=True,
                check=False,
            )

        logon_chk = subprocess.run(
            ["schtasks", "/query", "/tn", "ReclaimShield_Logon"],
            creationflags=CREATE_NO_WINDOW,
            capture_output=True,
            check=False,
        )
        if logon_chk.returncode != 0 and os.path.exists(shield_path):
            subprocess.run(
                [
                    "schtasks", "/create", "/tn", "ReclaimShield_Logon",
                    "/tr", f'pythonw.exe "{shield_path}"',
                    "/sc", "ONLOGON", "/rl", "HIGHEST", "/f",
                ],
                creationflags=CREATE_NO_WINDOW,
                capture_output=True,
                check=False,
            )
    except Exception:
        pass


def main():
    tick = 0
    while True:
        try:
            if not is_shield_running():
                resurrect_shield()
            tick += 1
            if tick >= 30:
                tick = 0
                ensure_hosts_integrity()
                ensure_scheduled_tasks()
        except Exception:
            pass
        time.sleep(0.5)

if __name__ == '__main__':
    main()
