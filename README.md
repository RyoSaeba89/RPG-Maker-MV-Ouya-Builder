# RPG Maker MV → OUYA Builder 🎮

Build a **single, self-contained OUYA APK** from your **RPG Maker MV** game —
no more decompiling / hacking a precompiled template APK with ApktoolGUI.
Drop your game in, press one button, get an APK.

- **Runtime:** Crosswalk `23.53.589.4` (**Chromium 53**, embedded — no separate
  runtime app), newer than the Chromium 44 template historically used by the
  community. Validated on real OUYA hardware (Android 4.1.2, Tegra 3).
- **Includes** the OUYA plugins (`AudioUnlockScreen.js`,
  `OuyaAudioFix.js` v3, optional `OuyaSoundPool.js`) and offline asset-optimization scripts.
- **Two ways to build:** locally (`build.bat` / `build.sh`) or **in the cloud
  with GitHub Actions** (zero install: fork → push → download the APK).

Full technical write-up (runtime choice, the MV audio-engine bugs and their
fixes, build system, debugging): **[docs/TECHNICAL.md](docs/TECHNICAL.md)**.

---

## 1. Prepare your game in RPG Maker MV

1. Copy `plugins/AudioUnlockScreen.js` and `plugins/OuyaAudioFix.js` into your
   project's `js/plugins/` and enable them in the Plugin Manager.
   **`AudioUnlockScreen` must be at the very TOP of the list.**
2. **Turn OFF the `MadeWithMV` plugin** (it conflicts with the audio unlock).
3. *(Recommended)* Run the asset optimizers on your project
   (see [Asset optimization](#4-asset-optimization) below).
4. Deploy with **File → Deployment → Web browsers**.

### What the plugins do

- **`AudioUnlockScreen.js`** — works around the strict media policy of
  Chromium on Android 4.x: the title screen asks the player to *press a
  button*, then *touch the touchpad*, which legitimately unlocks WebAudio and
  forces gamepad focus back to the game.
- **`OuyaSoundPool.js` (optional, v1.0)** — plays sound effects with
  Android's native audio instead of WebAudio: decoded once by Android at
  startup, no WebAudio decoding in the game's process, low latency; volume,
  pan and pitch kept, WebAudio fallback for anything it doesn't have
  (encrypted audio). Put it **below** `OuyaAudioFix`. Only works inside this
  wrapper (does nothing in a browser).
- **`OuyaAudioFix.js` (v3.1)** — fixes the engine bugs that made sounds
  go **mute until the game was restarted** (master-gain / BGM volume stuck
  at 0 after focus loss + silent `decodeAudioData` failures), stops SEs from
  being truncated when the hardware lags (native `onended` instead of a
  wall-clock timer), caches decoded SEs (no re-download/re-decode on every
  play), streams BGM over HTML5 Audio to save RAM, and caps simultaneous SEs.
  Its default audio formats are deliberate: **BGM stays `.m4a`** (streamed
  AAC goes through the Android *hardware* decoder — ogg would burn CPU),
  while **SE/ME/BGS use `.ogg`** (WebAudio decodes on the CPU either way,
  and ogg has no AAC priming gap and keeps BGS loop tags). With these
  defaults you can delete `audio/bgm/*.ogg` and `audio/se|me|bgs/*.m4a`
  from your deployment — about half of the audio payload.

---

## 2. Configure & build

1. Paste your web export into **`app/src/main/assets/www/`** so that
   `index.html` sits directly in that folder (delete `PUT_YOUR_GAME_HERE.txt`).
2. Edit **`game.properties`** (the only file you need to touch):
   ```properties
   appName=My RPG Maker Game
   packageId=com.mystudio.mygame   # MUST be unique per game!
   versionCode=1
   versionName=1.0
   ```
3. Replace the placeholder icons:
   - `app/src/main/res/mipmap-*/ic_launcher.png` (48/72/96/144 px)
   - `app/src/main/res/drawable-xhdpi/ouya_icon.png` (**732×412** — the big
     tile in the OUYA PLAY menu)

### Option A — build in the cloud (no install at all)

1. **Fork** this repository on GitHub.
2. Commit your game + `game.properties` + icons and **push**.
3. Open the **Actions** tab → the *Build OUYA APK* run → download the
   **ouya-apk** artifact. Done.

### Option B — build locally

Requirements: **JDK 11 or 17** and an **Android SDK** with
`platforms;android-30` and `build-tools;30.0.3` (no NDK needed).

```
build.bat        (Windows)
./build.sh       (Linux / macOS)
```

The APK lands in `dist/`. Without a `keystore.properties` it builds a
**debug** APK, which installs and runs perfectly on the OUYA. To ship a
properly signed release instead, create `keystore.properties` (gitignored):

```properties
storeFile=my-release-key.jks
storePassword=...
keyAlias=...
keyPassword=...
```

> Windows note: if you create `local.properties` yourself, write the SDK path
> with forward slashes (`sdk.dir=C:/Users/you/AppData/Local/Android/Sdk`) —
> backslashes silently corrupt `.properties` files.

> **Debug ⇄ release = saves lost.** The debug and release APKs are signed
> with different keys, so switching from one to the other means
> uninstalling, which **erases the player's saves** (localStorage). Pick one
> and stick to it, and keep your `.jks` + passwords safe: without them you
> can never ship an update that installs over the old one. To carry saves
> across anyway, see [docs/TECHNICAL.md §6](docs/TECHNICAL.md#6-saves-and-signing).

### Install on the console

```
adb connect <ouya-ip>:5555
adb install -r dist/game-debug.apk
```

The game appears in the OUYA **PLAY** menu (the manifest already carries
`tv.ouya.intent.category.GAME` and the `tv.ouya.icon` tile).

**Controls:** the OUYA pad works with MV's own gamepad support (O = OK,
A = cancel, U = shift, Y = menu, d-pad / left stick = move). The controller's
**Menu** button is sent to the game as **Escape** (MV: open the menu / cancel).

---

## 3. Performance plugins (recommended)

The OUYA has limited processing power. Alongside the two core plugins, use:

1. **`KODERA_optimization.js`** *(Mariusz 'koder' Chwalba)* — replaces core
   engine pieces with faster counterparts. Big FPS gain on weak hardware.
2. **`YEP_FpsSynchOption.js`** *(Yanfly)* — decouples engine updates from
   rendering; removes the input lag / stutter when the game drops below 60 FPS.

This wrapper also ships an `xwalk-command-line` asset with
`--ignore-gpu-blacklist --disable-canvas-aa`: the Tegra 3 is on Chromium's
GPU blacklist (without the flag drawing can silently fall back to slow
software), and on the OUYA MV draws with PIXI's **canvas** renderer (WebGL is
not available there, see TECHNICAL §4), where turning off canvas
antialiasing measured **+39 % fps**. If you ever suspect a flag causes
trouble on other devices, edit or delete
`app/src/main/assets/xwalk-command-line` (it must keep **LF** line endings —
`.gitattributes` enforces it).

---

## 4. Asset optimization

The OUYA has **1 GB of RAM shared with the OS** — asset size is the #1 cause
of crashes and stutter. The `tools/` folder has offline, one-command
optimizers (no TinyPNG account needed):

| Script | Needs | What it does |
|---|---|---|
| `optimize-images.(bat\|sh) <game>/img` | [pngquant](https://pngquant.org) | 8-bit palette PNGs, 60–80% smaller, no visible loss |
| `optimize-audio.(bat\|sh) <game>/audio` | [ffmpeg](https://ffmpeg.org) | SE/ME/BGS → mono 22.05 kHz (4× less decoded RAM), BGM → sane bitrate |

Run them on a **copy** of your project (they re-encode in place), then deploy.
With `OuyaAudioFix`'s default formats (BGM = m4a, SFX = ogg), also delete
`audio/bgm/*.ogg` and `audio/se|me|bgs/*.m4a` from the deployed folders.

Rules of thumb for OUYA-friendly games: avoid weather effects, fullscreen
animated pictures and huge tilesets; keep BGS loops short (they live in RAM
fully decoded); deploy **unencrypted** (decryption costs CPU on every load).

---

## 5. Repository layout

```
game.properties            # your game's name / package id / version
build.bat, build.sh        # one-button local build
docs/TECHNICAL.md          # full technical documentation
.github/workflows/         # cloud build (fork → push → APK artifact)
plugins/                   # the MV plugins to add to your project
tools/                     # asset optimizers (pngquant / ffmpeg) + console debug tools
app/
├─ libs/xwalk_core_library-23.53.589.4.aar   # Crosswalk runtime (committed)
└─ src/main/
   ├─ assets/www/          # ← paste your MV web export here
   ├─ assets/xwalk-command-line
   ├─ java/…/MainActivity.java               # thin XWalkView shell (+ Menu key)
   ├─ java/…/SoundBridge.java                # native SE player for OuyaSoundPool.js
   └─ res/                 # icons to replace + OUYA tile
```

**Crosswalk AAR provenance:** official Intel Crosswalk distribution
(`download.01.org`, now offline); mirrored on
[archive.org](https://archive.org/details/xwalkcorelibrary-23-53-589-4). It
ships arm + x86 native libs; the build filters to `armeabi-v7a`, so the final
APK is ~40 MB.

---

*Created for the OUYA Saviors Community (https://discord.gg/Sdhhuw2).
Long live the micro-console!*
