@echo off
setlocal EnableDelayedExpansion

title Reclaim Desktop Shield - Uninstaller (3-Day International Cooldown)

net session >nul 2>&1
if %errorLevel% neq 0 (
    echo [!] Administrator permissions required.
    echo Requesting elevation...
    powershell -Command "Start-Process cmd -ArgumentList '/c \"\"%~f0\"\"' -Verb RunAs"
    exit /b
)

cls
set "INSTALL_DIR=C:\ProgramData\ReclaimShield"

if not exist "%INSTALL_DIR%\uninstall_guard.py" (
    echo [!] Reclaim Desktop Shield is not currently installed in %INSTALL_DIR%.
    echo.
    pause
    exit /b 1
)

python "%INSTALL_DIR%\uninstall_guard.py"
echo.
pause
