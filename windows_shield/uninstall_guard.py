"""
Reclaim Desktop Shield - Tamper-Resistant 3-Day Uninstall Cooldown Guard
Enforces a mandatory 72-hour cooldown anchored strictly to international UTC time
(UDP NTP servers with HTTPS Date header fallback). Changing the Windows system clock
or disconnecting from the internet cannot bypass or accelerate this timer.
"""

import os
import sys
import json
import hmac
import time
import struct
import socket
import hashlib
import subprocess
import urllib.request
import email.utils
from datetime import datetime, timezone

COOLDOWN_SECONDS = 3 * 24 * 60 * 60  # 3 full days (72 hours = 259,200 seconds)
INSTALL_DIR = r"C:\ProgramData\ReclaimShield"
STATE_FILE = os.path.join(INSTALL_DIR, "cooldown_state.dat")
HOSTS_PATH = r"C:\Windows\System32\drivers\etc\hosts"
START_MARKER = "# === BEGIN RECLAIM SHIELD BLOCKLIST ==="
END_MARKER = "# === END RECLAIM SHIELD BLOCKLIST ==="
REG_SUBKEY = r"SOFTWARE\ReclaimShield"
REG_VALUE = "CooldownState"
INTERNAL_PEPPER = b"ReclaimShield-InternationalClock-72h-Guard-v2"

NTP_SERVERS = [
    "time.google.com",
    "time.cloudflare.com",
    "pool.ntp.org",
    "time.windows.com",
    "time.nist.gov",
]
NTP_DELTA = 2208988800  # Seconds between 1900-01-01 and 1970-01-01

HTTPS_TIME_ENDPOINTS = [
    "https://www.google.com",
    "https://www.cloudflare.com",
    "https://www.microsoft.com",
]


def query_ntp_utc(server: str, timeout: float = 2.5) -> int | None:
    """Queries a single NTP server (UDP port 123) and returns Unix UTC seconds."""
    packet = b"\x1b" + 47 * b"\x00"
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.settimeout(timeout)
    try:
        sock.sendto(packet, (server, 123))
        data, _ = sock.recvfrom(1024)
        if len(data) < 48:
            return None
        ntp_seconds = struct.unpack("!I", data[40:44])[0]
        unix_ts = ntp_seconds - NTP_DELTA
        if 1700000000 < unix_ts < 4102444800:
            return int(unix_ts)
    except Exception:
        return None
    finally:
        sock.close()
    return None


def query_https_date_utc(url: str, timeout: float = 3.0) -> int | None:
    """Fallback: fetches international Date header over HTTPS."""
    try:
        req = urllib.request.Request(url, method="HEAD")
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            date_hdr = resp.headers.get("Date")
            if not date_hdr:
                return None
            dt = email.utils.parsedate_to_datetime(date_hdr)
            if dt.tzinfo is None:
                dt = dt.replace(tzinfo=timezone.utc)
            unix_ts = int(dt.astimezone(timezone.utc).timestamp())
            if 1700000000 < unix_ts < 4102444800:
                return unix_ts
    except Exception:
        return None
    return None


def get_international_utc_timestamp() -> tuple[int | None, str]:
    """
    Returns (utc_epoch_seconds, source_description) from international clocks.
    Completely ignores the local Windows system clock.
    Returns (None, error_message) if offline or unreachable.
    """
    samples = []
    sources = []

    for server in NTP_SERVERS:
        ts = query_ntp_utc(server)
        if ts is not None:
            samples.append(ts)
            sources.append(f"NTP:{server}")
            if len(samples) >= 2 and abs(samples[0] - samples[1]) <= 60:
                # Two independent international NTP clocks agree
                return sorted(samples)[len(samples) // 2], ", ".join(sources)

    if samples:
        return sorted(samples)[len(samples) // 2], ", ".join(sources)

    # Fallback to HTTPS Date headers if UDP port 123 is blocked by firewall
    for url in HTTPS_TIME_ENDPOINTS:
        ts = query_https_date_utc(url)
        if ts is not None:
            samples.append(ts)
            sources.append(f"HTTPS:{url}")
            if len(samples) >= 2 and abs(samples[0] - samples[1]) <= 60:
                return sorted(samples)[len(samples) // 2], ", ".join(sources)

    if samples:
        return sorted(samples)[len(samples) // 2], ", ".join(sources)

    return None, "Could not reach international NTP/HTTPS time servers. Internet access is required."


def get_machine_secret() -> bytes:
    """Derives an HMAC key bound to this Windows MachineGuid."""
    guid = "unknown-machine"
    try:
        import winreg
        with winreg.OpenKey(winreg.HKEY_LOCAL_MACHINE, r"SOFTWARE\Microsoft\Cryptography") as key:
            val, _ = winreg.QueryValueEx(key, "MachineGuid")
            if val:
                guid = str(val)
    except Exception:
        pass
    return hashlib.sha256(INTERNAL_PEPPER + guid.encode("utf-8")).digest()


def sign_state(requested_utc: int, unlock_utc: int) -> str:
    payload = f"{requested_utc}:{unlock_utc}:{COOLDOWN_SECONDS}".encode("utf-8")
    return hmac.new(get_machine_secret(), payload, hashlib.sha256).hexdigest()


def encode_state(requested_utc: int, unlock_utc: int) -> str:
    data = {
        "requested_utc": int(requested_utc),
        "unlock_utc": int(unlock_utc),
        "cooldown_seconds": COOLDOWN_SECONDS,
        "sig": sign_state(int(requested_utc), int(unlock_utc)),
    }
    return json.dumps(data, separators=(",", ":"))


def parse_and_verify_state(raw: str | None) -> dict | None:
    if not raw:
        return None
    try:
        data = json.loads(raw)
        req = int(data["requested_utc"])
        unl = int(data["unlock_utc"])
        cd = int(data.get("cooldown_seconds", 0))
        sig = str(data["sig"])
        if cd != COOLDOWN_SECONDS or (unl - req) < COOLDOWN_SECONDS:
            return None
        expected = sign_state(req, unl)
        if not hmac.compare_digest(sig, expected):
            return None
        return data
    except Exception:
        return None


def read_registry_state() -> str | None:
    try:
        import winreg
        with winreg.OpenKey(winreg.HKEY_LOCAL_MACHINE, REG_SUBKEY) as key:
            val, _ = winreg.QueryValueEx(key, REG_VALUE)
            return str(val)
    except Exception:
        return None


def write_registry_state(raw: str | None):
    try:
        import winreg
        if raw is None:
            try:
                with winreg.OpenKey(
                    winreg.HKEY_LOCAL_MACHINE, REG_SUBKEY, 0, winreg.KEY_SET_VALUE
                ) as key:
                    winreg.DeleteValue(key, REG_VALUE)
            except Exception:
                pass
            return
        with winreg.CreateKey(winreg.HKEY_LOCAL_MACHINE, REG_SUBKEY) as key:
            winreg.SetValueEx(key, REG_VALUE, 0, winreg.REG_SZ, raw)
    except Exception:
        pass


def load_cooldown_state() -> tuple[dict | None, bool]:
    """
    Loads cooldown state from disk and registry.
    Returns (verified_state_or_None, was_tampered).
    """
    file_raw = None
    if os.path.exists(STATE_FILE):
        try:
            with open(STATE_FILE, "r", encoding="utf-8") as f:
                file_raw = f.read().strip()
        except Exception:
            file_raw = None

    reg_raw = read_registry_state()

    if file_raw is None and reg_raw is None:
        return None, False

    file_state = parse_and_verify_state(file_raw) if file_raw is not None else None
    reg_state = parse_and_verify_state(reg_raw) if reg_raw is not None else None

    if (file_raw is not None and file_state is None) or (reg_raw is not None and reg_state is None):
        return None, True

    if file_state and reg_state:
        if file_state["requested_utc"] != reg_state["requested_utc"] or file_state["unlock_utc"] != reg_state["unlock_utc"]:
            return None, True
        return file_state, False

    # If one copy was deleted while the other stayed intact & HMAC-verified, preserve and restore it
    valid = file_state or reg_state
    if valid:
        save_cooldown_state(valid["requested_utc"], valid["unlock_utc"])
    return valid, False


def save_cooldown_state(requested_utc: int, unlock_utc: int):
    raw = encode_state(requested_utc, unlock_utc)
    os.makedirs(INSTALL_DIR, exist_ok=True)
    if os.path.exists(STATE_FILE):
        subprocess.run(["attrib", "-r", "-h", STATE_FILE], capture_output=True, check=False)
    with open(STATE_FILE, "w", encoding="utf-8") as f:
        f.write(raw)
    subprocess.run(["attrib", "+r", "+h", STATE_FILE], capture_output=True, check=False)
    write_registry_state(raw)


def clear_cooldown_state():
    if os.path.exists(STATE_FILE):
        subprocess.run(["attrib", "-r", "-h", STATE_FILE], capture_output=True, check=False)
        try:
            os.remove(STATE_FILE)
        except Exception:
            pass
    write_registry_state(None)


def format_utc(ts: int) -> str:
    return datetime.fromtimestamp(ts, tz=timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")


def format_remaining(seconds: int) -> str:
    seconds = max(0, int(seconds))
    days, rem = divmod(seconds, 86400)
    hours, rem = divmod(rem, 3600)
    minutes, secs = divmod(rem, 60)
    return f"{days}d {hours}h {minutes}m {secs}s"


def perform_uninstall():
    print("\n[*] Cooldown verified. Stopping Guardian & Shield background processes...")
    # Stop guardian first so it cannot resurrect shield
    for target in ("reclaim_guardian", "reclaim_shield"):
        ps_cmd = (
            "Get-CimInstance Win32_Process -Filter \"Name = 'python.exe' OR Name = 'pythonw.exe'\" "
            "-ErrorAction SilentlyContinue | Where-Object { $_.CommandLine -like '*"
            + target
            + "*' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }"
        )
        subprocess.run(["powershell", "-NoProfile", "-Command", ps_cmd], capture_output=True, check=False)
        time.sleep(0.3)

    print("[*] Removing Windows Scheduled Tasks...")
    subprocess.run(["schtasks", "/delete", "/tn", "ReclaimShield_Boot", "/f"], capture_output=True, check=False)
    subprocess.run(["schtasks", "/delete", "/tn", "ReclaimShield_Logon", "/f"], capture_output=True, check=False)

    print("[*] Restoring Windows hosts file...")
    if os.path.exists(HOSTS_PATH):
        subprocess.run(["attrib", "-r", "-h", HOSTS_PATH], capture_output=True, check=False)
        try:
            with open(HOSTS_PATH, "r", encoding="utf-8", errors="ignore") as f:
                content = f.read()
            if START_MARKER in content and END_MARKER in content:
                s_idx = content.find(START_MARKER)
                e_idx = content.find(END_MARKER) + len(END_MARKER)
                clean = content[:s_idx].rstrip() + "\n" + content[e_idx:].lstrip()
                with open(HOSTS_PATH, "w", encoding="utf-8") as f:
                    f.write(clean)
        except Exception as e:
            print(f"[!] Warning updating hosts: {e}")
    subprocess.run(["ipconfig", "/flushdns"], capture_output=True, check=False)

    print("[*] Resetting DNS servers to automatic (DHCP)...")
    subprocess.run(
        [
            "powershell",
            "-NoProfile",
            "-Command",
            "Get-NetAdapter | Where-Object { $_.Status -eq 'Up' } | Set-DnsClientServerAddress -ResetServerAddresses -ErrorAction SilentlyContinue",
        ],
        capture_output=True,
        check=False,
    )

    print("[*] Cleaning up cooldown state and installation directory...")
    clear_cooldown_state()
    try:
        import winreg
        winreg.DeleteKey(winreg.HKEY_LOCAL_MACHINE, REG_SUBKEY)
    except Exception:
        pass

    # Schedule removal of INSTALL_DIR cleanly even while running from inside it
    cmd_cleanup = f'ping 127.0.0.1 -n 3 >nul & rmdir /S /Q "{INSTALL_DIR}"'
    subprocess.Popen(["cmd", "/c", cmd_cleanup], creationflags=0x08000000)

    print("\n======================================================================")
    print("  Reclaim Desktop Shield has been successfully uninstalled.")
    print("======================================================================")


def main():
    print("======================================================================")
    print("       RECLAIM DESKTOP SHIELD - 3-DAY COOLDOWN UNINSTALL GUARD")
    print("======================================================================")
    print("[*] Querying international UTC clock (system clock is ignored)...")

    intl_utc, time_source = get_international_utc_timestamp()
    if intl_utc is None:
        print(f"\n[BLOCKED] {time_source}")
        print("[BLOCKED] Uninstall cannot start or proceed offline.")
        sys.exit(1)

    print(f"[+] Verified International Time : {format_utc(intl_utc)}")
    print(f"    Time Source                 : {time_source}")
    print()

    state, tampered = load_cooldown_state()
    if tampered:
        print("[!] WARNING: Cooldown state tampering detected!")
        print("[!] Resetting cooldown state. A fresh 3-day cooldown is required.")
        clear_cooldown_state()
        state = None

    if state is None:
        print("Uninstalling Reclaim Shield requires a mandatory 3-day (72-hour) cooldown.")
        print("This timer uses international UTC time and cannot be bypassed by changing")
        print("your Windows system date or time.")
        print()
        choice = input("Type YES to start the 3-day uninstall cooldown (or anything else to cancel): ").strip()
        if choice.upper() != "YES":
            print("\n[*] Uninstall cancelled. Protection remains active.")
            return

        unlock_utc = intl_utc + COOLDOWN_SECONDS
        save_cooldown_state(intl_utc, unlock_utc)
        print("\n----------------------------------------------------------------------")
        print("[+] 3-Day Uninstall Cooldown STARTED.")
        print(f"    Started At (UTC)       : {format_utc(intl_utc)}")
        print(f"    Uninstall Allowed (UTC): {format_utc(unlock_utc)}")
        print(f"    Remaining Cooldown     : {format_remaining(COOLDOWN_SECONDS)}")
        print("----------------------------------------------------------------------")
        print("Reclaim Shield will remain fully active until the 3-day timer completes.")
        print("Re-run uninstall_shield.bat after that time to complete uninstallation.")
        return

    requested_utc = state["requested_utc"]
    unlock_utc = state["unlock_utc"]
    remaining = unlock_utc - intl_utc

    if remaining > 0:
        print("[LOCKED] 3-day uninstall cooldown is still active.")
        print(f"    Cooldown Requested     : {format_utc(requested_utc)}")
        print(f"    Uninstall Allowed (UTC): {format_utc(unlock_utc)}")
        print(f"    Time Remaining         : {format_remaining(remaining)}")
        print()
        print("Protection stays active until the international timer reaches 0.")
        choice = input("Enter C to CANCEL the pending uninstall and stay protected, or press Enter to exit: ").strip()
        if choice.upper() == "C":
            clear_cooldown_state()
            print("\n[+] Pending uninstall cancelled. Stay strong!")
        return

    print("[READY] 3-day international cooldown has completed!")
    print(f"    Requested At (UTC) : {format_utc(requested_utc)}")
    print(f"    Unlocked At (UTC)  : {format_utc(unlock_utc)}")
    print()
    confirm = input("Type UNINSTALL to remove Reclaim Shield, or C to cancel and stay protected: ").strip()
    if confirm.upper() == "UNINSTALL":
        perform_uninstall()
    elif confirm.upper() == "C":
        clear_cooldown_state()
        print("\n[+] Uninstall cancelled. Protection remains active!")
    else:
        print("\n[*] Uninstall aborted. Protection remains active.")


if __name__ == "__main__":
    main()
