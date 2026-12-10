@echo off
REM Forwards PC port 8554 to the phone's RTSP server over USB.
REM Requires: adb installed and USB debugging enabled on the phone.

where adb >nul 2>nul
if errorlevel 1 (
  echo adb not found. Install Android platform-tools first.
  exit /b 1
)

echo Connected devices:
adb devices

adb forward tcp:8554 tcp:8554
echo.
echo USB link active. In OBS use: rtsp://127.0.0.1:8554/
echo Keep this window open while streaming.
