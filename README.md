<p align="center"><img src="docs/images/banner.svg" alt="RPG Maker MV on your OUYA" width="100%"></p>

<p align="center">
  <a href="https://github.com/RyoSaeba89/RPG-Maker-MV-Ouya-Builder/releases/latest"><img src="https://img.shields.io/github/v/release/RyoSaeba89/RPG-Maker-MV-Ouya-Builder?color=e8452c&label=download" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/console-OUYA-e8452c" alt="OUYA">
  <img src="https://img.shields.io/badge/engine-RPG%20Maker%20MV-2f7fd1" alt="RPG Maker MV">
  <img src="https://img.shields.io/badge/build%20on-Windows%20%7C%20Linux-4aa83f" alt="Windows and Linux">
  <img src="https://img.shields.io/badge/to%20install-nothing-e0a800" alt="Nothing to install">
</p>

Turn your **RPG Maker MV** game into a **signed OUYA APK**: put your `www` folder in the pack, double-click, play.
No Java, no Android SDK, no plugin and no internet needed.

| | | |
|:-:|:-:|:-:|
| ![Title](docs/images/title.jpg) | ![Village](docs/images/village.jpg) | ![Volcano](docs/images/volcano.jpg) |
| ![Boss room](docs/images/throne.jpg) | ![Boss battle](docs/images/battle1.jpg) | ![Fire battle](docs/images/battle2.jpg) |

<p align="center"><i>"La quête du magicien", the game used to build and test this project, finished from start to end on an OUYA.<br>
(Pictures taken from the same export on a PC.)</i></p>

## 🎮 Make your APK

1. **[Download the pack](https://github.com/RyoSaeba89/RPG-Maker-MV-Ouya-Builder/releases/latest)** for Windows or Linux
   (64-bit PC) and unpack it.
2. In RPG Maker MV: **File → Deployment → Web browsers**.
3. Copy the `www` folder it creates into the pack, next to `make-apk`.
4. Add your pictures and version, also next to `make-apk`:

   | File | What it is | Without it |
   |---|---|---|
   | `banner.png` | big picture in the OUYA menu, 732×412 | a plain "MV" picture |
   | `icon.png` | small icon, 192×192 | your project's icon |
   | `game.properties` | version, build number, name, package id | file provided, version 1.0 |

5. Double-click **`make-apk.bat`** (Windows) or run **`./make-apk.sh`** (Linux). It explains
   what it needs, then lists the pictures, music and sounds it found and warns about what is missing. The signed APK is in `out`.

> 🔑 The first run creates **your own release key** in the `signing` folder. Keep a copy and do not share it: an update
> signed with another key cannot replace the installed game, and players would lose their saves.
> To release an update: new `www`, `versionCode` + 1, same `signing` folder.

**Install it:** copy the APK to the OUYA and open it there, or `adb connect <ouya-ip>:5555` then
`adb install -r "out/<name>.apk"`. The game shows up in the **PLAY** menu.

## 🚀 What you gain

Measured on a real OUYA with the game above:

| | MV as it is | With this builder |
|---|:-:|:-:|
| Maps | 12-20 fps | **44-58 fps** |
| Battle | 46 fps | **54 fps** |
| Menu | 14 fps | **60 fps** |
| Sound effect delay | 513 ms | **about 90 ms** |
| Music start | more than 4 s | **about 0.3 s** |

- **WebGL unlocked.** The browser engine refused the OUYA's graphics chip for one missing name in a list; the app adds it.
- **Fewer pixels, same picture.** The game is drawn at its own size and the display hardware enlarges it for free.
- **Native sound.** Android plays everything, so sound is on time and no longer goes silent after a while.
- **Pad ready at launch.** No need to touch the touchpad first.

A few short hitches remain while maps scroll. The full story is in **[docs/TECHNICAL.md](docs/TECHNICAL.md)**.

## 🧩 Plugins

**You need none, and the usual speed-up plugins are best removed.** Same game, same console, with and without them:

| Plugin | Verdict |
|---|---|
| `YEP_FpsSynchOption` | ❌ **Remove it.** The game slows down whenever the console draws under 60 fps (scrolling map: 54 game steps per second instead of 60). MV alone keeps the right speed. |
| `KODERA_optimization` | ➖ **Useless here.** No measurable gain any more. |
| `TDDP_PreloadManager` | 🚫 Ignored by the app: it loads everything in advance, too much for 1 GB of RAM. |
| `AudioUnlockScreen`, `OuyaAudioFix`, `OuyaSoundPool` | 🚫 Ignored by the app: this project's old plugins, now built in. |

Your gameplay plugins are kept as they are.

## 🕹️ Controls

| OUYA pad | In the game |
|---|---|
| 🟢 **O** | OK / talk |
| 🔴 **A** | Cancel |
| 🔵 **U** | Dash (Shift) |
| 🟡 **Y** or **Menu** | Open the menu |
| D-pad / left stick | Move |

## 💡 Good to know

- Music and sounds must be **`.m4a`** (MV exports them, encrypted ones work too). You can delete the `.ogg` copies.
- The OUYA closes a game about a second after it leaves the screen: save before going to the OUYA menu.
- The console has 1 GB of RAM: avoid huge pictures. `tools/optimize-images` ([pngquant](https://pngquant.org)) and
  `tools/optimize-audio` ([ffmpeg](https://ffmpeg.org)) shrink a **copy** of your project.
- A missing picture no longer stops the game: it is shown empty and named in the log.
- Not tested: GameStick, sleep and wake-up.

<details>
<summary><b>🛠️ Build from the source (developers)</b></summary>

Needs **JDK 11 or 17** and an Android SDK with `platforms;android-30` and `build-tools;30.0.3`.

- `build.bat "C:\path\to\export"` or `./build.sh /path/to/export`: APK in `dist/`. Without a `keystore.properties`
  (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) it is a debug APK.
- Or put the export in `app/src/main/assets/www/`, edit `game.properties` and push: GitHub Actions builds a debug APK
  (Actions tab, **ouya-apk** artifact).
- `pack/make-pack.sh <version>` makes the Windows and Linux packs.
- In `local.properties`, write the SDK path with forward slashes.

| Folder | Content |
|---|---|
| `app/` | Android app: `MainActivity`, `AudioEngine`, scripts added to the game (`assets/ouya/`), Crosswalk 23 |
| `pack/` | source of the ready-to-use pack |
| `shim/` | source of `libGLESxw.so`, which unlocks WebGL |
| `tools/` | asset optimizers and console debug tools |

Crosswalk (Chromium 53) is the official Intel build, unmodified in this repository and mirrored on
[archive.org](https://archive.org/details/xwalkcorelibrary-23-53-589-4).

</details>

---

<p align="center">Made for the <a href="https://discord.gg/Sdhhuw2">OUYA Saviors Community</a>. Long live the micro-console! 🟢🔵🟡🔴<br>
<sub>Community project, not affiliated with OUYA or the makers of RPG Maker. Licence: GPL-3.0.</sub></p>
