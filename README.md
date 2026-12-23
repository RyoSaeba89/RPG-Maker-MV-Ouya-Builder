# RPG Maker MV → OUYA Builder 🎮

Build a **single, self-contained OUYA APK** from your **RPG Maker MV** game —
no more decompiling / hacking a precompiled template APK with ApktoolGUI.
Drop your game in, press one button, get an APK.

- **Runtime:** Crosswalk `23.53.589.4` (**Chromium 53**, embedded — no separate
  runtime app), newer than the Chromium 44 template historically used by the
  community. Validated on real OUYA hardware (Android 4.1.2, Tegra 3).
- **No plugin to install:** the app adds its own scripts to your untouched export: WebGL rendering tuned for the
  Tegra 3, all sound played by Android, pad focus at launch, no touchpad screen.
- **Three ways to build:** the **ready-to-use pack** (nothing to install, no internet needed), locally from this
  repository (`build.bat` / `build.sh`) or in the cloud with GitHub Actions.

Full technical write-up (runtime choice, the MV audio-engine bugs and their
fixes, build system, debugging): **[docs/TECHNICAL.md](docs/TECHNICAL.md)**.

---

## Quick start: the ready-to-use pack

1. Download the pack for Windows or Linux (64-bit PC) from the
   [Releases page](https://github.com/RyoSaeba89/RPG-Maker-MV-Ouya-Builder/releases) and unpack it.
2. In RPG Maker MV: **File → Deployment → Web browsers**.
3. Copy the export's `www` folder into the pack, next to `make-apk`, then double-click `make-apk.bat` (Windows) or run
   `./make-apk.sh` (Linux).
4. The signed APK is in the pack's `out` folder.

Set the version (and the name and package id if you want) in the pack's `game.properties`.

The first run creates your own release signing key in the pack's `signing` folder: **keep a copy of it**, an update signed with
another key cannot replace the installed game. Icons and other details: see the pack's `README.txt`.

The rest of this page is for building from the repository.

---

## 1. Prepare your game in RPG Maker MV

1. *(Recommended)* Run the asset optimizers on your project
   (see [Asset optimization](#4-asset-optimization) below).
2. Deploy with **File → Deployment → Web browsers**.

That is all. If your game still has this builder's older plugins (`AudioUnlockScreen`, `OuyaAudioFix`,
`OuyaSoundPool`), they are ignored. `TDDP_PreloadManager` is ignored too: it loads everything in advance, which the
OUYA's memory cannot take, and stops the game when its index file is missing. A missing picture no longer stops the
game: it is shown empty and named in the log (`adb logcat`).

---

## 2. Configure & build

**Shortest way:** drop your export folder on `build.bat` (or `build.bat "C:\path\to\export"`,
`./build.sh /path/to/export`). The app's name and package id come from the game's title; to choose them, put a
copy of `game.properties` in the export folder. The icons are those of step 3 below. The manual way:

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

The OUYA has limited processing power. You can add to your project:

1. **`KODERA_optimization.js`** *(Mariusz 'koder' Chwalba)* — replaces core
   engine pieces with faster counterparts. Big FPS gain on weak hardware.
2. **`YEP_FpsSynchOption.js`** *(Yanfly)* — decouples engine updates from
   rendering; removes the input lag / stutter when the game drops below 60 FPS.

This wrapper also ships an `xwalk-command-line` asset with `--ignore-gpu-blacklist` (the Tegra 3 is on Chromium's
GPU blacklist) and `--disable-canvas-aa`. Edit or delete `app/src/main/assets/xwalk-command-line` if a flag causes
trouble on another device (it must keep **LF** line endings: `.gitattributes` enforces it).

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
**Sounds must be `.m4a`** (MV exports them). The `.ogg` copies can be deleted from the deployed folders.

Rules of thumb for OUYA-friendly games: avoid weather effects, fullscreen
animated pictures and huge tilesets; deploy **unencrypted** (decryption costs CPU on every load).

---

## 5. Repository layout

```
game.properties            # your game's name / package id / version
build.bat, build.sh        # one-button local build
docs/TECHNICAL.md          # full technical documentation
.github/workflows/         # cloud build (fork → push → APK artifact)
pack/                      # source of the ready-to-use pack (pack/make-pack.sh <version>)
shim/                      # source of libGLESxw.so, which unlocks WebGL
tools/                     # asset optimizers (pngquant / ffmpeg) + console debug tools
app/
├─ libs/xwalk_core_library-23.53.589.4.aar   # Crosswalk runtime (committed)
└─ src/main/
   ├─ assets/www/          # ← paste your MV web export here
   ├─ assets/xwalk-command-line
   ├─ java/…/MainActivity.java               # thin XWalkView shell (+ Menu key)
   ├─ java/…/AudioEngine.java                # all the game's sound
   ├─ assets/ouya/         # scripts added to the game (boot, core, audio, WebGL)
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
