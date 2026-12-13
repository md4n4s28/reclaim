"""
Reclaim Desktop Shield - Real-Time Smart Browser & Web Watchdog
Monitors open browser windows, tab titles, and search queries across all browsers.
Instantly intercepts explicit content and closes unauthorized tabs.
"""

import os
import sys
import time
import re
import ctypes
from typing import Set

# Win32 Constants
WM_CLOSE = 0x0010
VK_CONTROL = 0x11
VK_ESCAPE = 0x1B
VK_W = 0x57
KEYEVENTF_KEYUP = 0x0002

user32 = ctypes.windll.user32
kernel32 = ctypes.windll.kernel32

# Comprehensive adult search terms & domain keyword patterns
BLOCKED_PATTERNS = [
    r'\bporn\b',
    r'\bporno\b',
    r'\bpornography\b',
    r'\bpornhub\b',
    r'\bxvideos\b',
    r'\bxnxx\b',
    r'\bxhamster\b',
    r'\bhentai\b',
    r'\bbrazzers\b',
    r'\bbangbros\b',
    r'\bredtube\b',
    r'\byouporn\b',
    r'\bspankbang\b',
    r'\be-hentai\b',
    r'\bnhentai\b',
    r'\brule34\b',
    r'\beporner\b',
    r'\bchaturbate\b',
    r'\bstripchat\b',
    r'\bbongacams\b',
    r'\blivejasmin\b',
    r'\bcam4\b',
    r'\bcamsoda\b',
    r'\bmyfreecams\b',
    r'\bjav\b',
    r'\bxxx\b',
    r'\badult video\b',
    r'\bfree porn\b',
    r'\bsex video\b',
    r'\bhardcore\b',
    r'\bnsfw\b',
    r'\bonlyfans\b',
    r'\bdrtuber\b',
    r'\bmotherless\b',
    r'\byoujizz\b',
    r'\btube8\b',
    r'\btxxx\b',
    r'\bporntrex\b',
    r'\bpornpics\b',
    r'\bsxyprn\b',
    r'\bclips4sale\b',
    r'\bsexcam\b',
    r'\bcamgirl\b',
    r'\bbeeg\b',
    r'\bthumbzilla\b',
    r'\btnaflix\b',
    r'\bxhvid\b',
    r'\bxhcdn\b',
    r'\bmilf\b',
    r'\bincest\b',
    r'\berotica\b',
    r'\bliterotica\b',
    r'\bdoujinshi\b',
    r'\bcreampie\b',
    r'\bgangbang\b',
    r'\bnaked\s+girl\b',
    r'\bnude\s+(video|photo|pic)\b',
    r'\bindian\s+sex\b',
    r'\bdesi\s+(porn|sex)\b',
    r'\bjapanese\s+porn\b',
    r'\bplayboy\b',
    r'\bpenthouse\b',
    r'terabox',
    r'1024tera',
    r'nephobox',
    r'mirrobox',
    r'momerybox',
    r'freeterabox',
    r'4funbox',
    r'tibibox',
    r'terashare',
    r'terafileshare',
    r'teraboxlink',
    r'teraboxurl',
    r'teraboxshare',
    r'teradl',
    r'\bdubox\b',
    r'gibbig\.com'
]

COMPILED_PATTERNS = [re.compile(p, re.IGNORECASE) for p in BLOCKED_PATTERNS]

# Blocked desktop application executable substrings
BLOCKED_APP_EXE_TOKENS = ('terabox', 'dubox', 'nephobox')

# Supported web browser processes
TARGET_BROWSERS: Set[str] = {
    'chrome.exe',
    'msedge.exe',
    'brave.exe',
    'firefox.exe',
    'opera.exe',
    'opera_gx.exe',
    'vivaldi.exe',
    'arc.exe',
    'tor.exe',
    'waterfox.exe',
    'librewolf.exe',
    'browser.exe'
}

# Telegram desktop clients (monitored per-channel without killing the app)
TARGET_TELEGRAM_APPS: Set[str] = {
    'telegram.exe',
    'unigram.exe',
    'kotatogram.exe',
    'ayugram.exe',
    '64gram.exe'
}

TELEGRAM_CHANNEL_PATTERNS = [
    r'(?<![a-z0-9])(porn|porno|pornography|xxx|nsfw|hentai|nude|nudes|naked|boobs|tits|milf|incest|jav|fap|erotic|erotica|escort|mms|sex|18plus)(?![a-z0-9])',
    r'18\+',
    r'🔞',
    r't\.me/\+',
    r't\.me/joinchat',
    r'telegram\.me/\+',
    r'telegram\.me/joinchat',
    r'tg://join',
    r'\b(leaks?|viral\s+mms|viral\s+video|desi\s+bhabhi|bhabhi\s+sex|aunty\s+sex|adults?\s+only|paid\s+fun|vc\s+service)\b',
    r'\b(backup\s+channel|private\s+channel|vip\s+channel|secret\s+channel|main\s+hub|must\s+join|join\s+all|join\s+fast|before\s+delete)\b',
    r'\b(full\s+video|watch\s+full|uncensored|after\s+dark|web\s+series|ullu|altbalaji|direct\s+video|direct\s+link)\b',
    r'\bchannel\s*[12]\b',
]

COMPILED_TELEGRAM_PATTERNS = [re.compile(p, re.IGNORECASE) for p in TELEGRAM_CHANNEL_PATTERNS]
_last_telegram_escape = {}

def is_text_blocked(text: str) -> bool:
    if not text:
        return False
    lower = text.lower().replace('_', ' ')
    for pattern in COMPILED_PATTERNS:
        if pattern.search(lower):
            return True
    return False

def is_telegram_title_blocked(title: str) -> bool:
    if not title:
        return False
    normalized = title.strip().lower().replace('_', ' ')
    # Never block the bare Telegram app/home title
    if normalized in ('telegram', 'telegram desktop', 'telegram web', 'unigram'):
        return False
    if is_text_blocked(normalized):
        return True
    for pattern in COMPILED_TELEGRAM_PATTERNS:
        if pattern.search(normalized):
            return True
    return False

def exit_telegram_channel(hwnd: int):
    """Exits an open adult/redirect channel inside Telegram Desktop using Esc without closing Telegram."""
    now = time.time()
    if now - _last_telegram_escape.get(hwnd, 0.0) < 0.35:
        return
    _last_telegram_escape[hwnd] = now
    try:
        user32.SetForegroundWindow(hwnd)
        user32.keybd_event(VK_ESCAPE, 0, 0, 0)
        time.sleep(0.05)
        user32.keybd_event(VK_ESCAPE, 0, KEYEVENTF_KEYUP, 0)
    except Exception:
        pass

def close_tab_or_window(hwnd: int):
    """Closes the detected offending tab using Ctrl+W and WM_CLOSE."""
    try:
        # First send Ctrl+W keystroke to close the specific active tab
        user32.SetForegroundWindow(hwnd)
        user32.keybd_event(VK_CONTROL, 0, 0, 0)
        user32.keybd_event(VK_W, 0, 0, 0)
        time.sleep(0.05)
        user32.keybd_event(VK_W, 0, KEYEVENTF_KEYUP, 0)
        user32.keybd_event(VK_CONTROL, 0, KEYEVENTF_KEYUP, 0)
    except Exception:
        pass
    
    # Also post WM_CLOSE to ensure the window/tab terminates
    try:
        user32.PostMessageW(hwnd, WM_CLOSE, 0, 0)
    except Exception:
        pass

def terminate_blocked_app(hwnd: int, pid_val: int):
    """Closes window and terminates blocked desktop application process."""
    try:
        user32.PostMessageW(hwnd, WM_CLOSE, 0, 0)
    except Exception:
        pass
    try:
        h_term = kernel32.OpenProcess(0x0001, False, pid_val)  # PROCESS_TERMINATE
        if h_term:
            try:
                kernel32.TerminateProcess(h_term, 1)
            finally:
                kernel32.CloseHandle(h_term)
    except Exception:
        pass

def inspect_windows():
    EnumWindowsProc = ctypes.WINFUNCTYPE(ctypes.c_bool, ctypes.c_int, ctypes.c_int)
    
    def callback(hwnd, extra):
        if not user32.IsWindowVisible(hwnd):
            return True
        
        length = user32.GetWindowTextLengthW(hwnd)
        if length == 0:
            return True
        
        buff = ctypes.create_unicode_buffer(length + 1)
        user32.GetWindowTextW(hwnd, buff, length + 1)
        title = buff.value
        
        # Get process ID of window
        pid = ctypes.c_ulong()
        user32.GetWindowThreadProcessId(hwnd, ctypes.byref(pid))
        
        # Query process image executable name
        h_process = kernel32.OpenProcess(0x0400 | 0x0010, False, pid.value)
        if h_process:
            exe_buf = ctypes.create_unicode_buffer(1024)
            size = ctypes.c_ulong(1024)
            try:
                if kernel32.QueryFullProcessImageNameW(h_process, 0, exe_buf, ctypes.byref(size)):
                    exe_name = os.path.basename(exe_buf.value).lower()
                    if any(token in exe_name for token in BLOCKED_APP_EXE_TOKENS):
                        terminate_blocked_app(hwnd, pid.value)
                    elif exe_name in TARGET_TELEGRAM_APPS:
                        if is_telegram_title_blocked(title):
                            exit_telegram_channel(hwnd)
                    elif exe_name in TARGET_BROWSERS or exe_name == 'msedgewebview2.exe':
                        lower_title = title.lower()
                        is_tg_web = 'telegram' in lower_title or 't.me' in lower_title
                        if is_text_blocked(title) or (is_tg_web and is_telegram_title_blocked(title)):
                            close_tab_or_window(hwnd)
            finally:
                kernel32.CloseHandle(h_process)
                
        return True

    user32.EnumWindows(EnumWindowsProc(callback), 0)

def kill_blocked_background_processes():
    """Terminates headless/tray instances or installers of blocked apps (e.g. TeraBox)."""
    try:
        import psutil
        for p in psutil.process_iter(['pid', 'name']):
            try:
                pname = (p.info.get('name') or '').lower()
                if any(token in pname for token in BLOCKED_APP_EXE_TOKENS):
                    p.kill()
            except (psutil.NoSuchProcess, psutil.AccessDenied):
                continue
    except Exception:
        pass

def ensure_guardian_alive():
    """Mutual watchdog check: ensure reclaim_guardian.py is running."""
    try:
        import psutil
        current_pid = os.getpid()
        guardian_found = False
        for p in psutil.process_iter(['pid', 'name', 'cmdline']):
            try:
                if p.info['pid'] == current_pid:
                    continue
                cmdline = p.info.get('cmdline') or []
                cmd_str = ' '.join(cmdline).lower()
                if 'reclaim_guardian.py' in cmd_str:
                    guardian_found = True
                    break
            except (psutil.NoSuchProcess, psutil.AccessDenied):
                continue
                
        if not guardian_found:
            script_dir = os.path.dirname(os.path.abspath(__file__))
            guardian_path = os.path.join(script_dir, 'reclaim_guardian.py')
            if os.path.exists(guardian_path):
                import subprocess
                subprocess.Popen(['pythonw', guardian_path], creationflags=0x08000000)
    except Exception:
        pass

def main():
    loop_counter = 0
    while True:
        try:
            inspect_windows()

            # Sweep background/tray blocked processes every ~1s and guardian heartbeat every ~3s
            loop_counter += 1
            if loop_counter % 5 == 0:
                kill_blocked_background_processes()
            if loop_counter >= 15:
                loop_counter = 0
                ensure_guardian_alive()
        except Exception:
            pass
        time.sleep(0.2)

if __name__ == '__main__':
    main()
