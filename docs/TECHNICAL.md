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
- `--disable-canvas-aa`: on the OUYA, MV renders through PIXI's canvas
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
- expose `SoundBridge` as `window.OuyaAudio` for `OuyaSoundPool.js` (§3.7).
  It loads nothing until the plugin asks, so games without the plugin pay
  nothing.

---

## 2. Build system

| Tool | Version | Note |
|---|---|---|
| Android Gradle Plugin | 7.4.2 | last major line that still builds `minSdk 16` |
| Gradle | 7.6.4 (wrapper, pinned) | works with **JDK 11 through 17** |
| compileSdk / build-tools | 30 / 30.0.3 | |
| minSdk / targetSdk | 16 / 21 | OUYA = API 16; target ≤22 avoids the runtime-permission model |
| NDK | none | Crosswalk's `.so` files are prebuilt; we only package them |

All per-game settings live in **`game.properties`** at the repo root;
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

### GitHub Actions

`.github/workflows/build-apk.yml` builds the debug APK on every push (JDK 17,
SDK packages installed via `sdkmanager`) and uploads it as the `ouya-apk`
artifact — so contributors can fork, push their game, and download an APK
without installing anything locally. The workflow fails early with a clear
message if `assets/www/index.html` is missing.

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

## 3. The MV audio engine on old Android — what breaks and how it's fixed

This is the heart of the project. The analysis below is based on the MV core
scripts (`rpg_core.js` / `rpg_managers.js`, MV 1.5–1.6 and the community
corescript).

### 3.1 How the stock engine plays a sound effect

Every single `AudioManager.playSe(se)` call:

1. creates a **new `WebAudio` object**, which fires a **new XHR** for the
   audio file — even if the same SE played 200 times already;
2. runs **`decodeAudioData()`** on the whole file — a full software decode
   allocating a fresh PCM `AudioBuffer` every time (a 2 s stereo 44.1 kHz SE
   is ~700 KB of Float32 per play);
3. builds a `source → gain → panner → masterGain` node chain;
4. schedules the stop with **`setTimeout(stop, duration)`** computed once at
   start time;
5. passes **no error callback** to `decodeAudioData` — and `xhr.onload`
   ignores HTTP errors — so any failure is 100 % silent: the SE just never
   plays.

On a Tegra 3 with 1 GB of shared RAM this is a slow-motion disaster:
constant decode spikes, heavy allocation churn, and — as memory pressure
builds over a session — decodes start failing *silently and permanently*.

### 3.2 The "sounds go mute until relaunch" failure chain

Two independent engine paths can mute audio and never restore it:

- **WebAudio master fade.** On `visibilitychange → hidden` the engine ramps
  the **master gain node** to 0 (`_fadeOut(1)`), restoring it on `show`
  (`Utils.isMobileDevice()` is true on the OUYA, so this path is active). The
  OUYA touchpad steals browser focus (see §3.4); if the matching show event
  is missed or the ramp lands on a stalled context clock, the master gain
  stays at 0 → **every WebAudio sound (SE/ME/BGS) is silent while the
  HTML5-streamed BGM keeps playing** — the classic symptom.
- **Html5Audio hide handler.** `Html5Audio._onHide()` sets the BGM element's
  volume **straight to 0** — no `_shouldMuteOnHide()` check at all — with the
  same stuck-mute risk for the music.

Add the silent decode failures from §3.1 and you get the reported behavior:
sound drops out "randomly", and only restarting the app (fresh Chromium
process, fresh AudioContext) fixes it.

### 3.3 `OuyaAudioFix.js` v3.1 — the fixes, point by point

| # | Stock behavior | Fix |
|---|---|---|
| 1 | master gain faded to 0 on hide, can stay stuck | `WebAudio._shouldMuteOnHide()` → `false`; `Html5Audio._onHide/_onShow` → no-ops |
| 2 | nothing ever un-suspends a wedged context | 3 s watchdog: `ctx.resume()` (with `.catch`) when suspended/interrupted; snaps the master gain back to `WebAudio._masterVolume` if it drifted (with mute-on-hide disabled, *nothing* legitimate ever ramps it) |
| 3 | decode failures are invisible and permanent | error callback on `decodeAudioData` + one retry after 500 ms; a second failure skips that one sound instead of crashing the game |
| 4 | XHR + full decode on every play | LRU cache (default 24 entries) of decoded SE `AudioBuffer`s keyed by URL; cache hits load **synchronously**, so a cached SE starts on the same frame with zero allocation. `addLoadListener` is patched to fire immediately when the buffer is already ready, preserving the stock async contract for third-party plugins |
| 5 | `setTimeout` stop timer truncates SEs when the audio clock lags behind wall time (common under load) | native `sourceNode.onended` (guarded against stale nodes after a pitch-change restart); `setTimeout + 200 ms` slack only as a fallback for engines without `onended` |
| 6 | nodes never `disconnect()`ed (the leak fixed in v2) | explicit `disconnect()` of source/gain/panner + `onended = null` on removal |
| 7 | a `PannerNode` is built for every sound, panned or not | panner skipped when `pan === 0` (the vast majority of SEs) — one less node per sound |
| 8 | unbounded simultaneous SEs | cap (default 6, oldest cut first) + 32 ms wall-clock dedupe of the same SE name (parallel events love double-firing the same sound) |

### 3.4 Audio formats: why BGM = `.m4a` and SFX = `.ogg`

MV forces `.m4a` on every mobile device. Half of that reason is iOS (Safari
cannot play ogg); the half that matters on the OUYA is:

- an `<audio>` element playing **AAC** goes through **MediaCodec — the
  Android hardware decoder** (the Tegra 3's media block);
- **ogg vorbis** in the media element is decoded **in software by Chromium's
  ffmpeg**, i.e. on the same starved CPU that runs your game.

Since this plugin streams BGM through HTML5 Audio (see below), **BGM must
stay `.m4a`** to keep the music decode off the CPU.

SE/ME/BGS go through WebAudio's `decodeAudioData`, which is **always a
software decode regardless of format**. There `.ogg` is the better choice:

- no AAC "priming samples" gap (~2000 samples of encoder delay) at the start
  of each sound;
- the `LOOPSTART`/`LOOPLENGTH` vorbis comments used by looping BGS survive
  (the engine parses them in `_readLoopComments`).

Hence the plugin's split default (`BGM Format = M4A`, `SFX Format = OGG`),
implemented by re-picking the file extension **per folder** in
`AudioManager.createBuffer`. With these defaults, `audio/bgm/*.ogg` and
`audio/se|me|bgs/*.m4a` can be deleted from the deployment — about half the
audio payload. If a deployment only contains `.m4a` (old mobile exports), set
`SFX Format = M4A`.

### 3.5 Why BGM streams over HTML5 Audio at all

WebAudio keeps sounds as **fully decoded PCM in RAM**: `44100 Hz × 2 ch ×
4 bytes ≈ 0.34 MB per second`, so a 3-minute stereo BGM is **~60 MB** — on a
console with 1 GB shared with the OS. HTML5 Audio streams and decodes
incrementally (and in hardware, per §3.4). BGS/ME still go through WebAudio
(they need loop points / pitch), which is why the asset script downsamples
them to mono 22.05 kHz — a 4× cut of their decoded footprint.

### 3.6 `AudioUnlockScreen.js` — the unlock sequence

Chromium on Android blocks all audio until a *user gesture* — and **gamepad
input does not count as a gesture**; only a real touch/click does.
Additionally, touching the OUYA touchpad makes the browser steal focus from
the canvas, killing gamepad input.

The plugin integrates with the title screen: it hides the command window,
asks the player to *press any button* (which wakes the Gamepad API), then to
*touch the touchpad* (a legitimate native gesture that unlocks WebAudio and
HTML5 Audio), then re-asserts canvas focus several times and reveals the
menu. It must sit **at the top of the plugin list**, and the **MadeWithMV
splash must be off** (it draws over the unlock instructions and swallows the
first inputs). This flow is deliberate and battle-tested — it is shipped
unmodified from the original plugin repo.

---

### 3.7 `OuyaSoundPool.js` + `SoundBridge` — native sound effects (optional)

The plugin calls `OuyaAudio.preload('audio/se')`; `SoundBridge` then loads
every `.ogg`/`.m4a` under `www/audio/se` in a background thread and
`AudioManager.playSe` / `playStaticSe` play through it (volume × SE volume ×
master volume, pan, pitch as playback rate). Anything it doesn't have
(encrypted `.rpgmvo`, a failed load) falls back to WebAudio; `stopSe` stops
both.

- **Short sounds → `SoundPool`.** Decoded once by Android, low latency.
- **Sounds longer than 1.9 s → `MediaCodec` + `AudioTrack`.** On the OUYA
  (Android 4.1) SoundPool decodes into a 1 MB cache that overflows on
  anything longer than about **2 seconds, whatever the format** (16 kHz mono
  overflows like 44.1 kHz): logcat says `AudioCache: Heap size overflow`, the
  load still reports success, and the sound plays silent. So longer sounds
  are decoded to PCM with `MediaCodec` at startup (capped at 4 MB each,
  24 MB in total, in the Java heap) and each play streams them through its own
  small `AudioTrack`.

Measured on an OUYA with a 109-sound MV game: 89 sounds in SoundPool, 20
decoded for AudioTrack (5.8 MB), no overflow.

---

## 4. Performance guidance (Tegra 3, 1 GB shared RAM)

- **WebGL is not available on the OUYA in this runtime.** Measured on the
  console: `Graphics.isWebGL()` is `false` and PIXI uses its
  `CanvasRenderer`. Crosswalk 23's WebGL requires `OES_packed_depth_stencil`,
  which the Tegra 3 driver lacks. So the 2D canvas path is the one to optimize
  (`--disable-canvas-aa`, §1), and canvas-heavy effects cost the most.
- **Community plugins:** `KODERA_optimization.js` (faster core internals) and
  Yanfly's `YEP_FpsSynchOption.js` (decouples engine updates from rendering —
  removes the input-lag spiral when dropping below 60 fps).
- **Images:** `tools/optimize-images.(bat|sh)` runs
  [pngquant](https://pngquant.org) over `img/` — 8-bit palette PNGs, 60–80 %
  smaller, no visible loss (offline equivalent of TinyPNG).
- **Audio:** `tools/optimize-audio.(bat|sh)` re-encodes SE/ME/BGS to **mono
  22.05 kHz** (4× less decoded RAM, inaudible on TV speakers) and BGM to a
  sane bitrate (AAC 128 kbps / vorbis q4).
- **Game design:** avoid weather effects, animated fullscreen pictures and
  screen-wide tints; keep BGS loops short (fully decoded in RAM); deploy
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

Keep the release `.jks` and its passwords: every update must be signed with
the same key to install over the previous version (and keep its saves).

---

*Created for the OUYA Saviors Community (https://discord.gg/Sdhhuw2).
Long live the micro-console!*
