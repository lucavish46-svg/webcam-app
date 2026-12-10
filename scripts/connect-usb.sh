#!/usr/bin/env bash
# One-command USB webcam setup: ./connect-usb.sh
# Installs adb automatically if missing (brew on macOS, apt on Debian/Ubuntu,
# or a direct download otherwise), then forwards the phone's webcam to
# rtsp://127.0.0.1:8554/ for OBS.
set -euo pipefail

if command -v adb >/dev/null 2>&1; then
  ADB=adb
else
  ADB="$HOME/.webcam-app/platform-tools/adb"
  if [ ! -x "$ADB" ]; then
    echo "adb not found. Installing it one time (about 10 MB)..."
    mkdir -p "$HOME/.webcam-app"
    if command -v brew >/dev/null 2>&1; then
      brew install android-platform-tools
      ADB=adb
    elif command -v apt-get >/dev/null 2>&1; then
      sudo apt-get install -y adb
      ADB=adb
    else
      case "$(uname -s)" in
        Darwin) URL="https://dl.google.com/android/repository/platform-tools-latest-darwin.zip" ;;
        *) URL="https://dl.google.com/android/repository/platform-tools-latest-linux.zip" ;;
      esac
      TMP=$(mktemp -d)
      if command -v curl >/dev/null 2>&1; then curl -fsSL -o "$TMP/pt.zip" "$URL";
      else wget -qO "$TMP/pt.zip" "$URL"; fi
      unzip -q -o "$TMP/pt.zip" -d "$HOME/.webcam-app"
      rm -rf "$TMP"
    fi
  fi
  [ -x "$ADB" ] || { echo "Could not install adb automatically. Install Android platform-tools and retry."; exit 1; }
  echo "adb installed."
fi

echo "Connected devices:"
"$ADB" devices

"$ADB" forward tcp:8554 tcp:8554
echo
echo "USB link active. In OBS use: rtsp://127.0.0.1:8554/"
echo "Keep this terminal open while streaming."
