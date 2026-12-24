# RPG Maker MV → OUYA — technical documentation

This document explains how this builder packages an RPG Maker MV game for the
**OUYA** (NVIDIA Tegra 3, Android 4.1.2 "Jelly Bean", API 16), the engine
bugs it works around, and the reasoning behind every non-obvious choice.
For the quick-start, see the [README](../README.md).

---

## 1. Why a Crosswalk wrapper

The OUYA runs Android 4.1, whose system WebView is the old **WebKit** one
(the Chromium-based WebView only arrived in Android 4.4). That WebView has no
W3C Gamepad API, a weak Canvas 2D, no usable WebGL and flaky audio — an
RPG Maker MV game (PIXI + WebGL + WebAudio + Gamepad API) cannot run in it.

[Crosswalk](https://crosswalk-project.org/) is Intel's embeddable Chromium
runtime (discontinued in 2017, but the binaries are archived). We use it in
**embedded mode**: the Chromium runtime is compiled into the app, producing a
single self-contained APK — no separate runtime app to install.

- **Version:** `xwalk_core_library-23.53.589.4` → **Chromium 53**, the last
  Crosswalk generation that still supports Android 4.1. This is newer than
  the Chromium 44 (Crosswalk 15) template APK historically passed around the
  OUYA community — Chromium 53 has a faster rendering path, more complete
  WebAudio/WebGL, and it was validated on real OUYA hardware by the
  [BitWars OUYA port](https://github.com/RyoSaeba89/BitWars), which this
  wrapper is derived from.
- **Provenance:** the AAR in `app/libs/` originates from the official
  Crosswalk distribution (`download.01.org`, now offline) and is mirrored on
  [archive.org](https://archive.org/details/xwalkcorelibrary-23-53-589-4).
  Its top-level `classes.jar` is a stub — the real API lives in the inner
  `libs/xwalk_core_library.jar`; Gradle handles this automatically.
- **ABI:** the AAR ships `armeabi-v7a` (38 MB) and `x86` (58 MB) native
  libraries; `abiFilters 'armeabi-v7a'` drops the x86 one (the OUYA is ARM
  only), keeping the APK around 40 MB plus your game.

### Chromium command-line flags (`assets/xwalk-command-line`)

Crosswalk's `XWalkViewDelegate.readCommandLine` reads Chromium switches from
an `xwalk-command-line` file in the APK assets. This wrapper ships:

```
xwalk --ignore-gpu-blacklist --disable-canvas-aa
```

- The **Tegra 3 is on Chromium's GPU blacklist**; without
  `--ignore-gpu-blacklist` the runtime can silently fall back to software
  drawing.
- `--disable-canvas-aa` (only matters if WebGL is off, `?canvas`): MV then renders through PIXI's canvas
  renderer (§4), and Chromium antialiases every rotated/scaled `drawImage`.
  Turning that off measured **+39 % fps** (24.6 → 34.2 fps on a canvas
  stress test: 2 full-screen layers + 100 rotated sprites, Crosswalk 23 on
  an OUYA). Edges of rotated sprites are a little less smooth. Other 2D
  canvas switches were measured and rejected: `--disable-accelerated-2d-canvas`
  and `--force-display-list-2d-canvas` both fall back to software drawing
  (~4 fps).

**The file must use LF line endings.** Crosswalk reads it byte for byte: with
CRLF (what Git produces on Windows with `core.autocrlf=true`) the last switch
becomes `--switch\r` and Chromium silently ignores it. `.gitattributes`
forces LF for this file. If you ever suspect a flag causes trouble on a
different device, delete the file — everything else keeps working.

### The Java shell (`MainActivity`)

`MainActivity extends XWalkActivity`; in embedded mode `onXWalkReady()` fires
once the bundled runtime is initialized, and there we:

- `XWalkPreferences.ANIMATABLE_XWALK_VIEW = false` — backs the view with a
  `SurfaceView`, the fastest compositing path on the Tegra 3;
- `XWalkPreferences.REMOTE_DEBUGGING = BuildConfig.DEBUG` — debug APKs can be
  inspected with `chrome://inspect` over adb, release APKs cannot;
- load `file:///android_asset/www/index.html` fullscreen/immersive with
  `FLAG_KEEP_SCREEN_ON`, and forward `onResume/onPause/onDestroy` to the
  `XWalkView` (`pauseTimers()` on pause, so the game halts cleanly when the
  console goes to the menu);
- map the controller's **Menu** button to **Escape** (MV's "menu / cancel").
  The OUYA delivers a Menu press as a down+up pair at release time and MV
  samples keys once per frame, so Escape is held for 100 ms;
- expose `AudioEngine` as `window.OuyaAudio` (§3) and `Display` as `window.OuyaDisplay` (§4);
- give the page the focus at launch, so the pad works without touching the touchpad.

The OUYA's system closes a hidden app within a second or so (`No longer want ... hidden #2` in the log): going to the
OUYA menu ends the game, it is not a crash.

---

## 2. Build system

`-Pgame=<folder>` (what `build.bat <folder>` passes) builds an export from anywhere without copying it into the
repository. The export is never modified: only the packaged copy of `index.html` gets one more line, which loads
`assets/ouya/boot.js` just before `js/main.js`.

`boot.js` lets MV load all the game's plugins, then adds `OuyaCore.js`, `OuyaAudio.js` and `OuyaWebGL.js` after them. No
plugin of the game is disabled or changed (v2.0 to v2.2 skipped `TDDP_PreloadManager` and this project's old plugins).

| Tool | Version | Note |
|---|---|---|
| Android Gradle Plugin | 7.4.2 | last major line that still builds `minSdk 16` |
| Gradle | 7.6.4 (wrapper, pinned) | works with **JDK 11 through 17** |
| compileSdk / build-tools | 30 / 30.0.3 | |
| minSdk / targetSdk | 16 / 21 | OUYA = API 16; target ≤22 avoids the runtime-permission model |
| NDK | none | Crosswalk's `.so` files are prebuilt; we only package them |

When building from the source (the pack asks questions instead, see below), all
per-game settings live in **`game.properties`** at the repo root;
`app/build.gradle` reads it and injects:

- `packageId` → `applicationId` (the Java package of the shell stays
  `com.ouyasaviors.mvwrapper` — Android allows them to differ, so users never
  touch Java code or the manifest);
- `appName` → a generated `app_name` string resource (`resValue`);
- `versionCode` / `versionName` → as-is.

Signing: with no `keystore.properties`, `build.bat`/`build.sh` produce a
**debug APK**, which sideloads and runs fine on the OUYA. Providing a
`keystore.properties` (gitignored) switches to a signed release build.

`gradle.properties` sets `android.enableResourceOptimizations=false` so the
release build keeps literal resource paths (`res/drawable-xhdpi/ouya_icon.png`)
instead of AAPT2's shortened ones — friendlier to community tooling that
inspects APKs. (AAPT2 still appends a harmless `-v4` version qualifier to the
density folder; the OUYA launcher resolves the tile through the resource ID in
the manifest meta-data, so this does not matter.)

### The ready-to-use pack (`pack/`)

`pack/make-pack.sh <version>` writes the Windows and Linux packs to `dist/`. Each holds a reduced Java 17 runtime
(jlink, Eclipse Temurin), `template.apk` (`gradlew assembleRelease -Ptemplate`: the app without a game, unsigned),
Google's `apksig` and `make-apk.jar` (`pack/src/MakeApk.java`), plus the optional plugins of `pack/files/bonus`. No Android SDK is needed: MakeApk rewrites the string
pools of the compiled manifest and `resources.arsc` (name, package id, version), adds the game under `assets/www`
with one more script line in `index.html`, aligns the uncompressed files to 4 bytes and signs (v1 + v2).

MakeApk asks the name, version, build number and package id; Enter takes the proposed answer. They are saved after a
successful build in `settings/<package id>.properties`, with the game's RPG Maker title, which finds them again the next
time (last number of the version + 1, build + 1). A smaller build number, or the package id of another game, is refused.
`game.properties` (packs 2.0 and 2.1) is still read for a game never made with this pack: always in a dropped export
folder, next to `make-apk` only while `settings` does not exist. Without a keyboard (script) the proposed answers are
used; `MVOUYA_ASK=1` reads the answers from the standard input. `pack/test-make-apk.sh` checks all this.

### GitHub Actions

`.github/workflows/build-apk.yml` builds the debug APK on every push (JDK 17,
SDK packages installed via `sdkmanager`) and uploads it as the `ouya-apk`
artifact — so contributors can fork, push their game, and download an APK
without installing anything locally. The build is skipped with a warning
if `assets/www/index.html` is missing.

### OUYA manifest specifics

- `tv.ouya.intent.category.GAME` + `android.intent.category.LEANBACK_LAUNCHER`
  on the launcher activity → the sideloaded game appears in the OUYA **PLAY**
  menu (and in Android TV launchers).
- `<meta-data android:name="tv.ouya.icon" .../>` → the 732×412 tile.
- `android:screenOrientation="landscape"`, `Theme.NoTitleBar.Fullscreen`,
  `android:extractNativeLibs="true"` (Crosswalk `dlopen`s `libxwalkcore.so`),
  and the `INTERNET` permission (required by Crosswalk even for local
  `file://` content).

---

## 3. Sound: everything goes through Android

Measured on the OUYA, from the call in the game to the sound in the console's final mix:

| Sound | MV's own engine | this builder |
|---|---|---|
| sound effect (median) | 513 ms | about 90 ms |
| jingle, ambience, music | several seconds | under 0.3 s |

What went wrong with the browser's audio:

- MV downloads and decodes the file again on **every** play, and Chromium 53 opens a new Android decoder each time.
- Music is decoded whole into RAM before it starts.
- After an interruption MV could stay **mute for good**: it schedules a fade-out when the page is hidden, the audio
  clock stops, and the fade-in is then placed *before* the end of the fade-out. The volume ends at 0.

What replaces it: `assets/ouya/OuyaAudio.js` gives MV objects with the same interface as its own `WebAudio`, and
`AudioEngine.java` plays them:

- effects up to 1.9 s (89 of 109 in the test game) are decoded once into a `SoundPool`. Longer ones decode to silence there on
  Android 4.1 (1 MB limit), so they are decoded while they play, with their first 500 ms kept ready;
- music, ambience and jingles are decoded while they play, with volume, pan, pitch, fades, position, and exact loops
  (`LOOPSTART` / `LOOPLENGTH` tags, or the whole file);
- the expected format is `.m4a` (or its encrypted form `.rpgmvm`, decrypted once into the app's cache). `.ogg` is only a
  fallback: it plays, but Android 4.1 misplaces its loop points and resume position by up to 2 s;
- the page's calls only queue work: starting a sound takes Android 4.1 several milliseconds.

Focus and autoplay: `setMediaPlaybackRequiresUserGesture(false)` and `XWalkView.requestFocus()` in `MainActivity`.

---

## 4. Performance guidance (Tegra 3, 1 GB shared RAM)

- **WebGL** works. Crosswalk refuses it only because the driver does not list `GL_OES_packed_depth_stencil`.
  `libGLESxw.so` (source in `shim/`) forwards every GLES2 call to the driver, adds that name and emulates the packed
  buffer with an 8-bit stencil and a 16-bit depth one; a driver that has the extension (Mali-400) is left alone. The
  build changes one library name in the packaged
  `libxwalkcore.so` so that Crosswalk loads it (`patchXwalk` in `app/build.gradle`); nothing is recompiled.
- **`OuyaWebGL.js`** removes GPU work MV does for nothing: neutral tone filter, window pass, repeating shader on
  pictures that do not repeat, four 2048x2048 tileset copies.
- **`OuyaCore.js`** draws at the game's own size (816x624 by default); the display hardware enlarges it for free.
- **GameStick (Mali-400/450).** PIXI asks for a WebGL canvas without alpha. There, Crosswalk leaves uncontrolled
  transparency in its buffers: the title flickers, then the screen stays black while the game runs. `OuyaCore.js` asks
  for alpha on these GPUs only; the picture stays opaque because PIXI clears to opaque black.
- **`PrettySleekGauges`** (not handled by the app). Its enemy bars, one picture as big as the screen, are cleared and
  drawn again at each game step, and MV runs several steps per frame when it is late: 3 fps in battle on the GameStick.
  The optional plugin `pack/files/bonus/PrettySleekGaugesFix.js` draws them only when an enemy or a gauge changes, once
  per frame (compared: 0 pixel of difference): 18-21 fps.
- **Animations** are MV's own, unchanged. A hue other than 0 recolours the whole picture in JavaScript at first use, and
  a flash recolours the enemy's picture at each step: both are slow on the GameStick.
- Frames really drawn per second on the test game (MV skips draws when it is late, so its own counter misleads):
  maps 12-20 -> 44-58, menu 14 -> 60, battle 46 -> 54.
- **Community speed-up plugins are not needed.** One run each on the OUYA, village map scrolling, game steps per second
  (60 = right speed) / frames drawn per second: with `KODERA_optimization` and `YEP_FpsSynchOption` 48 / 44, without
  KODERA 54 / 48, without YEP 60 / 47, without both 60 / 48. With its default setting, YEP makes one game step per
  frame, so the game slows down below 60 fps; MV's own loop catches up. KODERA's faster loops bring no measurable gain.
- **Images:** `tools/optimize-images.(bat|sh)` runs
  [pngquant](https://pngquant.org) over `img/` — 8-bit palette PNGs, 60–80 %
  smaller, no visible loss (offline equivalent of TinyPNG).
- **Audio:** `tools/optimize-audio.(bat|sh)` re-encodes SE/ME/BGS to **mono
  22.05 kHz** (4× less decoded RAM, inaudible on TV speakers) and BGM to a
  sane bitrate (AAC 128 kbps).
- **Game design:** avoid weather effects, animated fullscreen pictures and
  screen-wide tints; deploy
  **unencrypted** (decryption costs CPU on every single file load).

---

## 5. Debugging on the console

```sh
adb connect <ouya-ip>:5555
adb install -r dist/game-debug.apk
```

- Debug builds expose the page to **`chrome://inspect`** in a desktop
  Chromium over adb — console, profiler, the works.
- `logcat` is noisy by design: Crosswalk probes newer Android APIs at
  startup, so `dalvikvm: Could not find method …` and
  `NetworkChangeNotifier … link failed` lines are **expected and harmless**,
  as is the `cr_MediaResource: Unable to configure metadata extractor` probe
  (Chromium's own pipeline still plays the audio).
- The OUYA's `HypervisorService` watchdog force-stops apps flooded with
  synthetic `adb shell input` events — test with a real controller.
- `tools/cdp-eval.mjs` evaluates JS in the running game from the command
  line (debug APK, Node 22+):
  ```sh
  adb forward tcp:9222 localabstract:<package.id>_devtools_remote
  node tools/cdp-eval.mjs "Graphics.isWebGL() + ' ' + SceneManager._scene.constructor.name"
  ```
- `tools/diag.sh` samples, once per second, CPU per core, CPU/GPU/memory
  clocks, memory-controller load, temperature, free RAM and the busiest
  threads of the game, to find what limits the frame rate (needs root):
  ```sh
  adb push tools/diag.sh /data/local/tmp/
  printf 'sh /data/local/tmp/diag.sh <package.id> 60\nexit\n' | adb shell su
  adb pull /data/local/tmp/diag.txt
  ```
  (On the OUYA, `su -c` does not work: pipe the commands into `su`.) Note that
  Android's `top` reports a thread's CPU % out of all 4 cores: 25 % = one
  core saturated.

---

## 6. Saves and signing

MV saves to `localStorage`. For a `file://` page, Crosswalk keeps it in
`/data/data/<package.id>/app_xwalkcore/Default/Local Storage/file__0.localstorage`
(an SQLite file). Debug and release APKs are signed with different keys, so
going from one to the other requires an uninstall, which deletes that file.
To carry saves over (root needed):

1. Before uninstalling, copy the `.localstorage` file to `/sdcard`, then
   `adb pull` it to the PC.
2. Install the new APK and **don't launch it yet**.
3. Recreate `app_xwalkcore/Default/Local Storage/`, copy the file back, and
   give the folders and the file to the app's user (`ls -ln /data/data/` shows
   its uid): `chown <uid>.<uid> app_xwalkcore app_xwalkcore/Default
   "app_xwalkcore/Default/Local Storage" "…/file__0.localstorage"`.
   If `app_xwalkcore` stays owned by root, Crosswalk cannot unpack its
   resources there and the game crashes at startup with
   `Check failed: base::i18n::InitializeICU()`.

Keep the release key and its passwords (the `signing` folder of the pack): every update must be signed with
the same key to install over the previous version (and keep its saves).

---

*Created for the OUYA Saviors Community (https://discord.gg/Sdhhuw2).
Long live the micro-console!*
