# SpotifyX10

A Spotify client for the Sony Xperia X10 Mini (Android 2.1). The app talks to the Spotify Web API **directly over TLS 1.3** — wolfSSL is bundled as a native library, since Android 2.1's own TLS stack can't negotiate with modern servers. The Python/Flask server is only needed for audio streaming on the phone speaker.

```
┌─────────────────┐  TLS 1.3/wolfSSL  ┌─────────────┐
│  Xperia X10 Mini│ ◄───────────────► │ Spotify API  │   control: search, playlists,
│  (Android 2.1)  │                   │              │   play/pause, devices, volume
│                 │       HTTP        ┌──────────────┐     HTTPS      ┌─────────────┐
│                 │ ◄───────────────► │  Flask Server │ ◄────────────► │ Spotify API  │
└─────────────────┘   port 5000       │  (Python)     │   OAuth2 +     │              │
                     REST + stream    │  librespot    │   Web API      │              │
                                      │  + FFmpeg    │                └─────────────┘
                                      └──────────────┘
```

**Direct mode** (default once configured): the app calls `api.spotify.com` itself — no server needed, and remote control works on any network, not just your LAN. **Server mode** is still used for the `/stream` audio pipeline (librespot + FFmpeg) and remains available as a full fallback.

## Prerequisites

- Python 3.8+
- FFmpeg (`brew install ffmpeg` on macOS, `sudo apt install ffmpeg` on Linux)
- librespot (Spotify Connect client)
- Android Studio (with SDK platform 28 installed)
- A Spotify Premium account
- A Spotify Developer app (for client ID/secret)

## 1. Spotify Developer App

1. Go to https://developer.spotify.com/dashboard
2. Create a new app
3. Set the redirect URI to `https://localhost:5001/callback`
4. Note your **Client ID** and **Client Secret**

## 2. Install librespot

librespot decodes Spotify audio and pipes it to FFmpeg for transcoding.

```bash
# Install Rust toolchain
curl --proto '=https' --tlsv1.2 -sSf https://sh.rustup.rs | sh
source ~/.cargo/env

# Linux only: install ALSA headers
sudo apt install libasound2-dev pkg-config

# Build librespot from source (v0.6.0 has issues; use dev branch)
git clone https://github.com/librespot-org/librespot.git
cd librespot
cargo build --release --locked
cp target/release/librespot ~/.cargo/bin/
```

Verify: `librespot --version`

## 3. Server Setup

```bash
cd server/

# Create and activate a virtual environment
python3 -m venv venv
source venv/bin/activate

# Install Python dependencies
pip install -r requirements.txt

# Set environment variables
export SPOTIFY_CLIENT_ID="your_client_id"
export SPOTIFY_CLIENT_SECRET="your_client_secret"
export SPOTIFY_REDIRECT_URI="https://localhost:5001/callback"

# Start the server
python app.py
```

The server starts two listeners:
- **HTTP on port 5000** — for the X10 Mini (can't do HTTPS)
- **HTTPS on port 5001** — for the Spotify OAuth callback (self-signed cert auto-generated)

On first run, open `http://localhost:5000` in a browser and click "Log in with Spotify" to authenticate. Tokens are cached in `server/.spotify_token_cache` and auto-refresh.

### Environment Variables

| Variable | Required | Default | Description |
|---|---|---|---|
| `SPOTIFY_CLIENT_ID` | Yes | — | From Spotify Developer Dashboard |
| `SPOTIFY_CLIENT_SECRET` | Yes | — | From Spotify Developer Dashboard |
| `SPOTIFY_REDIRECT_URI` | No | `https://localhost:5001/callback` | Must match dashboard setting |
| `SERVER_PORT` | No | `5000` | HTTP port (HTTPS = port + 1) |

### Server API Endpoints

| Endpoint | Method | Description |
|---|---|---|
| `/api/auth/status` | GET | Check if authenticated |
| `/api/auth/url` | GET | Get Spotify OAuth URL |
| `/api/search?q=` | GET | Search tracks |
| `/api/playlists` | GET | User's playlists |
| `/api/playlists/<id>/tracks` | GET | Playlist tracks |
| `/api/player` | GET | Current playback state |
| `/api/player/devices` | GET | Available devices |
| `/api/player/play` | PUT | Play (supports uris, context_uri, offset) |
| `/api/player/pause` | PUT | Pause |
| `/api/player/next` | POST | Next track |
| `/api/player/previous` | POST | Previous track |
| `/api/player/volume` | PUT | Set volume |
| `/api/player/device` | PUT | Transfer playback |
| `/api/image?url=` | GET | Proxy album art from Spotify CDN |
| `/stream` | GET | MP3 audio stream |
| `/api/stream/status` | GET | Stream status |
| `/api/stream/flush` | POST | Flush stream buffer |

### Audio Streaming Pipeline

```
librespot (Spotify Connect) → raw PCM (s16le, 44100Hz, stereo)
    → FFmpeg → MP3 128kbps
    → /stream endpoint → X10 Mini MediaPlayer
```

The server registers as a Spotify Connect device named **"SpotifyX10"**. When the X10 app detects playback on this device, it automatically starts playing the `/stream` audio on the phone speaker.

## 4. Direct Mode (no server needed)

Direct mode lets the app talk to the Spotify Web API itself over TLS 1.3 (wolfSSL native library, `libwolfssljni.so`, armeabi). Remote control — search, playlists, devices, volume, playback — works on any network without the Flask server. The server is still required for audio streaming to the phone speaker.

### Get a refresh token

The OAuth consent screen can't run on the X10 Mini's 2010 browser, so you authorize once on a modern device and give the app the resulting refresh token (it doesn't expire):

1. Set up and start the Flask server (below), then open `http://localhost:5000` in a browser and log in with Spotify.
2. Read the refresh token from the server's token cache:
   ```bash
   python3 -c "import json; print(json.load(open('server/.spotify_token_cache'))['refresh_token'])"
   ```

### Configure the app

1. Open SpotifyX10 on the phone
2. Scroll to **Direct Spotify (no server)**:
   - **Client ID** — from your Spotify Developer app (same one the server uses)
   - **Client Secret** — same
   - **Refresh Token** — from the step above
3. Tap **Connect Direct**

The app verifies the token over TLS, saves it, and auto-connects on future launches. Both modes can be active at once: control goes direct, and the X10 speaker button uses the server's stream if one is configured.

### Technical notes

- **TLS**: wolfSSL v5.7.6-stable, TLS 1.3, ChaCha20-Poly1305 only (AES-GCM has alignment issues on ARMv6), forced 32-bit ARM mode, Java-side DNS resolution with SNI. Rebuild the `.so` with `./build-wolfssl.sh` (requires Docker).
- **CAs**: `app/src/main/assets/cacerts.pem` — 8 roots (DigiCert G2/G3 cover `api.spotify.com` and `i.scdn.co`, Starfield G2 covers `accounts.spotify.com`). Certificate verification is never disabled.
- **Polling**: direct mode polls player state every 5s instead of 3s — each poll is a full TLS handshake on a 600 MHz CPU.
- **Secrets**: the client secret is stored in the app's private `SharedPreferences`. Fine for a personal device; don't ship this APK around.

## 5. Android App Setup

### Build Requirements

- Android Studio (any recent version)
- Android SDK Platform 28 (Android 9.0)
- Gradle 5.6.4 (bundled via wrapper)
- AGP 3.6.4

### Build Steps

1. Open `android/SpotifyX10/` in Android Studio
2. If prompted about Gradle version, keep the existing wrapper (5.6.4)
3. Sync Gradle
4. Build > Make Project (or `./gradlew assembleDebug`)
5. Install the APK on the X10 Mini via USB:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

### Build Notes

- `android.enableAapt2=false` in `gradle.properties` — required for compatibility
- `cruncherEnabled = false` in app build.gradle — prevents AAPT from corrupting PNGs
- `useLibrary 'org.apache.http.legacy'` — the app uses Apache HttpClient (removed in newer SDKs)
- No external dependencies — everything uses Android framework APIs
- App UI is built programmatically in Java; the widget uses XML layouts (`widget_now_playing.xml`)
- Java 1.7 source/target compatibility (API 7 constraint)

### Gradle Wrapper

If `gradlew` fails because `gradle-wrapper.jar` is missing:

```bash
cd android/SpotifyX10/
gradle wrapper --gradle-version 5.6.4
```

Or download the JAR manually into `gradle/wrapper/`.

## 6. Connecting the App

1. Start the server on your computer
2. Connect the X10 Mini to the same WiFi network
3. Open SpotifyX10 on the phone
4. Either:
   - Tap **Scan Network** to auto-discover the server
   - Or enter the server IP/port manually (e.g., `HTTP` / `192.168.1.x` / `5000`)
5. Tap **Connect**

If the server shows "Not logged in", open the server URL in a browser on any device and authenticate with Spotify first.

## 7. Usage

### Remote Control

The app controls Spotify playback on any of your devices:
- **Search** — find and play tracks
- **Playlists** — browse your playlists
- **Devices** — switch playback between Spotify Connect devices
- **Prev / Play / Pause / Next** — playback controls
- **Volume** — adjust via slider
- **Album art** — displayed on the now-playing screen, fetched via the server's image proxy

### Audio Streaming

Play audio directly on the X10 Mini speaker:
- When Spotify is playing on the **SpotifyX10** device, the app auto-connects to the audio stream
- Tap **Disconnect** to stop local playback and pause Spotify
- Playback controls (next/prev/play/pause) work while streaming — the app flushes the audio buffer and reconnects on track changes

### Now Playing Widget

A home screen widget that shows the current track, artist, album art, and playback controls:
- **Album art** — appears on the left side once a track is playing (shared from the app's cached image, no extra download)
- **Tap track name or album art** — launches the app
- **Prev / Play-Pause / Next** — control playback directly from the home screen
- Widget updates are sent from HomeActivity while the app is in the foreground

### Launcher Icon

Uses the classic 2010 Spotify icon, downscaled from a 128px source into `mipmap-ldpi` (36x36), `mipmap-mdpi` (48x48), and `mipmap-hdpi` (72x72).

## Device Constraints

The Xperia X10 Mini has significant limitations that shaped every design decision:

| Spec | Value | Impact |
|---|---|---|
| Android version | 2.1 (API 7) | No fragments, no modern libraries, no emoji |
| RAM | 128 MB | Minimal object allocation, no image caching |
| CPU | 600 MHz ARM | 8-thread network scan, simple UI |
| Screen | 240 x 320 (LDPI) | Compact layout, landscape side-by-side mode |
| TLS | Old stack | Solved: bundled wolfSSL gives TLS 1.3 for direct Spotify API access |
| Emoji | Not supported | All UI uses ASCII text (Prev, Play, Next, etc.) |

## Troubleshooting

**Server won't start — port in use**
```bash
kill $(lsof -t -i:5000 -i:5001)
```

**SpotifyX10 device not found**
Open Spotify on your computer/phone and manually select "SpotifyX10" as the playback device once. After the first connection, the app can find it automatically.

**librespot skips tracks / ExpectedEntry("data") errors**
Some tracks/playlists have DRM that librespot can't handle. Try a different playlist. This is content-specific, not a bug in the setup.

**No audio on the X10 speaker**
The `PlayerService` retries up to 5 times with 3-second gaps. Check the server logs for streaming errors. Ensure playback is active on the SpotifyX10 device in Spotify.

**Audio delay on track skip**
The app flushes the server buffer and restarts `MediaPlayer` with a 1.5-second delay on next/prev. Some delay is unavoidable due to the streaming pipeline.

**Launcher icon not showing**
After installing, reboot the phone or remove and re-add the app shortcut. Old Android launchers cache icons aggressively.

**Build fails with IndexOutOfBoundsException on resources**
Make sure `android.enableAapt2=false` is in `gradle.properties` and `cruncherEnabled = false` is in `app/build.gradle`.

## Autostart

### macOS (launchd)

Create the plist — update the paths and credentials to match your setup:

```bash
cat > ~/Library/LaunchAgents/com.spotifyx10.server.plist << 'EOF'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>Label</key>
    <string>com.spotifyx10.server</string>
    <key>ProgramArguments</key>
    <array>
        <string>/Users/johgutie/Documents/spotifyx10/server/venv/bin/python</string>
        <string>/Users/johgutie/Documents/spotifyx10/server/app.py</string>
    </array>
    <key>WorkingDirectory</key>
    <string>/Users/johgutie/Documents/spotifyx10/server</string>
    <key>EnvironmentVariables</key>
    <dict>
        <key>SPOTIFY_CLIENT_ID</key>
        <string>YOUR_CLIENT_ID</string>
        <key>SPOTIFY_CLIENT_SECRET</key>
        <string>YOUR_CLIENT_SECRET</string>
        <key>PATH</key>
        <string>/usr/local/bin:/usr/bin:/bin:/Users/johgutie/.cargo/bin</string>
    </dict>
    <key>RunAtLoad</key>
    <true/>
    <key>KeepAlive</key>
    <true/>
    <key>StandardOutPath</key>
    <string>/tmp/spotifyx10.log</string>
    <key>StandardErrorPath</key>
    <string>/tmp/spotifyx10.log</string>
</dict>
</plist>
EOF
```

The `PATH` must include the directories where `ffmpeg` and `librespot` are installed (e.g., `/usr/local/bin` for Homebrew, `~/.cargo/bin` for librespot).

Load and manage:
```bash
launchctl load ~/Library/LaunchAgents/com.spotifyx10.server.plist     # enable (starts now + on login)
launchctl unload ~/Library/LaunchAgents/com.spotifyx10.server.plist   # disable

launchctl start com.spotifyx10.server   # start manually
launchctl stop com.spotifyx10.server    # stop

tail -f /tmp/spotifyx10.log             # view logs
```

### Linux (systemd)

```bash
sudo tee /etc/systemd/system/spotifyx10.service << 'EOF'
[Unit]
Description=SpotifyX10 Server
After=network.target

[Service]
Type=simple
User=YOUR_USER
WorkingDirectory=/path/to/spotifyx10/server
Environment=SPOTIFY_CLIENT_ID=YOUR_CLIENT_ID
Environment=SPOTIFY_CLIENT_SECRET=YOUR_CLIENT_SECRET
Environment=PATH=/usr/local/bin:/usr/bin:/bin:/home/YOUR_USER/.cargo/bin
ExecStart=/path/to/spotifyx10/server/venv/bin/python app.py
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF

sudo systemctl daemon-reload
sudo systemctl enable --now spotifyx10   # enable + start
```

Manage:
```bash
sudo systemctl status spotifyx10         # check status
sudo systemctl stop spotifyx10           # stop
sudo systemctl restart spotifyx10        # restart
journalctl -u spotifyx10 -f             # view logs
```
