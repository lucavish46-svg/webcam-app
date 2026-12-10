#!/usr/bin/env bash
# Forwards PC port 8554 to the phone's RTSP server over USB.
# Requires: adb installed and USB debugging enabled on the phone.
set -euo pipefail

if ! command -v adb >/dev/null; then
  echo "adb not found. Install Android platform-tools first." >&2
  exit 1
fi

echo "Connected devices:"
adb devices

adb forward tcp:8554 tcp:8554
echo
echo "USB link active. In OBS use: rtsp://127.0.0.1:8554/"
echo "Keep this terminal open while streaming."
