# webcam-app

Turns an Android phone into a wireless **or USB-tethered** webcam + microphone for your PC.
The app runs a small RTSP server on the phone; any software that accepts an RTSP source
(OBS Studio, VLC, ffmpeg, …) connects to it directly. No accounts, no cloud, everything
stays on your local network or USB cable.

**⬇ [Download webcam-app.apk (latest)](https://github.com/lucavish46-svg/webcam-app/releases/download/latest/webcam-app.apk)** · [All releases](https://github.com/lucavish46-svg/webcam-app/releases)

## How it works

```
Phone [camera + mic] --H.264/AAC over RTSP--> PC (OBS, VLC, …)
        Wi-Fi:  rtsp://<phone-ip>:8554/
        USB:    rtsp://127.0.0.1:8554/  (via adb port forward)
```

Built on [RootEncoder](https://github.com/pedroSG94/RootEncoder) + its
[RTSP-Server](https://github.com/pedroSG94/RTSP-Server) plugin (Apache 2.0).
Video: H.264, 1280x720 @ ~2.5 Mb/s. Audio: AAC 128 kb/s stereo.

## Install (no Android Studio needed)

Works on Android 7.1 (Nougat) and newer — one APK covers all supported versions.

1. Go to the repo's **Releases** page and download `webcam-app.apk` from the
   **latest** release (built automatically by GitHub Actions on every change to `main`).
2. Open the downloaded file on your phone. Android will ask to allow installs from
   your browser/files app — allow it once, then tap **Install**.
3. Open the app, grant camera + microphone permission, and you're live.

Developers can still build it themselves:

```bash
./gradlew assembleDebug        # output: app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/debug/app-debug.apk
```

On first launch the app asks for camera and microphone permission — grant both.
The screen shows a live preview and the RTSP URL(s) it serves.

### Easy launch

- **Auto-start**: opening the app starts the webcam right away — tap the app icon and
  you're live (after granting permissions once).
- **Quick Settings tile**: pull down the notification shade, edit your tiles and add
  **Webcam**. Then one tap from any screen starts or stops the stream, no need to
  open the app at all.

## Use over Wi-Fi (no cable)

1. Put the phone and the PC on the same Wi-Fi network.
2. Open the app and tap **Start webcam**.
3. In OBS: **Sources → + → Media Source** → uncheck *Local File* →
   **Input**: `rtsp://<phone-ip>:8554/` (the exact URL is shown in the app).
4. Audio arrives in the same source — no separate microphone setup needed.

### Low-latency Wi-Fi (SRT mode)

RTSP buffers network hiccups, so delay can grow over Wi-Fi. **SRT mode** keeps the
delay flat (~0.2–0.5 s) even on a shaky network:

1. On the PC, find your IP address (`ipconfig` on Windows, `ip addr` on Linux/macOS),
   e.g. `192.168.1.50`.
2. In OBS: **Sources → + → Media Source** → uncheck *Local File* → **Input**:
   `srt://0.0.0.0:9710?mode=listener`
3. In the app: tap **Mode: SRT (low latency)** → enter the PC's IP → **Start webcam**.
   The phone dials the PC; OBS picks the stream up automatically.
4. Allow OBS through the Windows firewall prompt if one appears (UDP port 9710).

## Use over USB (no Wi-Fi, lowest latency)

1. Enable **USB debugging** on the phone (Settings → Developer options) and plug it in.
2. Double-click the helper script once (it installs adb itself on first run, no other
   setup needed) and keep the window open while you stream:
   - Windows: `scripts\connect-usb.bat`
   - macOS/Linux: `./scripts/connect-usb.sh`
3. In OBS, use **Media Source** with input `rtsp://127.0.0.1:8554/`.

This is the most reliable option: constant ~0.3 s delay, no Wi-Fi jitter, no dropped
frames, and the phone charges over the cable during long streams.

## Tips

- **Low latency in OBS** (Media Source properties):
  - Set *Buffering / Network buffering* to **0 MB**
  - Enable *Use hardware decoding when available*
  - In *FFmpeg options* (or "Input options"), add: `-fflags nobuffer -flags low_delay`
  - For the absolute lowest latency, use the USB mode below — the stream then travels over the cable, not the network.
- **Rotation**: turn the phone and the picture in OBS follows, even with the phone's
  auto-rotate switched off. The video frame stays 1280x720; portrait content is shown
  upright with black bars on the sides, so OBS never needs to reconnect. In OBS you can
  crop/fit the source however you like.
- **Background use**: the stream runs in a foreground service (persistent notification),
  so you can switch apps while streaming. Keeping the app on screen is still most reliable,
  since Android may pause cameras in some background situations.
- **Better quality**: edit `VIDEO_WIDTH/HEIGHT/BITRATE` in
  `app/src/main/java/com/lucavish46/webcam/WebcamService.kt` (e.g. 1920x1080 @ 4 Mb/s).

## Security note

The RTSP server has no authentication, so **anyone on the same network can watch the
stream** while it is running. Use it on a network you trust (home Wi-Fi, USB) and stop
the stream when you are done.

## Project layout

```
app/src/main/java/com/lucavish46/webcam/
  MainActivity.kt   preview, permissions, start/stop UI
  WebcamService.kt  foreground service owning the RTSP server (RootEncoder)
scripts/            adb USB-forward helpers
```
