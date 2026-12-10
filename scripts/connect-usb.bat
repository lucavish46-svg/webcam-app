@echo off
REM One-click USB webcam setup: double-click this file.
REM Installs adb automatically on first run (about 10 MB, saved in your user folder),
REM then forwards the phone's webcam to rtsp://127.0.0.1:8554/ for OBS.
setlocal enabledelayedexpansion

set "ADB="
where adb >nul 2>nul
if not errorlevel 1 (
    set "ADB=adb"
    goto :found
)

set "ADB=%LOCALAPPDATA%\WebcamApp\platform-tools\adb.exe"
if exist "!ADB!" goto :found

echo adb not found. Downloading it one time (about 10 MB)...
powershell -NoProfile -Command "[Net.ServicePointManager]::SecurityProtocol='Tls12'; Invoke-WebRequest -Uri 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile \"$env:TEMP\platform-tools.zip\"; Expand-Archive -Force \"$env:TEMP\platform-tools.zip\" \"$env:LOCALAPPDATA\WebcamApp\"; Remove-Item \"$env:TEMP\platform-tools.zip\""
if not exist "!ADB!" (
    echo Could not download adb automatically. Install Android platform-tools manually and retry.
    pause
    exit /b 1
)
echo adb installed.

:found
echo Connected devices:
"!ADB!" devices

"!ADB!" forward tcp:8554 tcp:8554
echo.
echo USB link active. In OBS use: rtsp://127.0.0.1:8554/
echo Keep this window open while streaming. Close it when done.
pause
