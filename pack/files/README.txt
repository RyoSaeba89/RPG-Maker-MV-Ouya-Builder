RPG Maker MV -> OUYA
====================
Nothing to install, no internet needed.

1. In RPG Maker MV: File > Deployment > Web browsers.
2. Copy the "www" folder it creates into this folder, next to make-apk.
3. Add your pictures and set the version (see below).
4. Windows: double-click make-apk.bat
   Linux:   ./make-apk.sh
   It explains what it needs, waits for Enter, lists what it found and warns about what is missing.
5. Your signed APK is in the "out" folder.

For another game, replace the www folder and check game.properties. You can also leave the export where
it is: drop its folder on make-apk.bat, or ./make-apk.sh /path/to/that/folder

To install it: copy it to the OUYA (USB stick, download...) and open it there,
or with adb:  adb connect <ouya-ip>:5555  then  adb install -r "out/<name>.apk"

No plugin to add to your game. Nothing in your export is changed.

PICTURES (PNG files, next to the www folder)
  banner.png   732x412   the big picture of your game in the OUYA menu.
                         Without it: a plain "MV" picture.
  icon.png     192x192   the small icon.
                         Without it: your project's icon (www/icon/icon.png).

VERSION, NAME, PACKAGE ID: game.properties, explained inside.

MUSIC AND SOUNDS (www/audio)
  bgm = music, bgs = ambience, me = jingles, se = sound effects.
  They must be .m4a: RPG Maker MV exports them, there is nothing to do.
  Encrypted sounds (.rpgmvm) work too. A sound you add yourself must be there
  as .m4a. The .ogg copies are not used, delete them for a smaller APK.

If you drop an export folder on make-apk instead, put banner.png, icon.png and
game.properties in that folder: those of the pack are not used then.

TO RELEASE AN UPDATE: new www folder, versionCode + 1, same signing folder.

SIGNING KEY: the first run creates your own release key in the "signing"
folder, and every game you make with this pack uses it. Keep a copy of it and
do not share it.
An update signed with another key cannot replace the installed game: players
would have to uninstall it and lose their saves.
To use your own key, edit signing/keystore.properties.

Source, documentation: https://github.com/RyoSaeba89/RPG-Maker-MV-Ouya-Builder
Licences: see the "licenses" folder.
