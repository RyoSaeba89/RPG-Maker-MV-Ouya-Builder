RPG Maker MV -> OUYA
====================
Nothing to install, no internet needed.

1. In RPG Maker MV: File > Deployment > Web browsers.
2. Copy the "www" folder it creates into this folder, next to make-apk.
3. Set the version in game.properties (and the name and package id if you want).
4. Windows: double-click make-apk.bat
   Linux:   ./make-apk.sh
5. Your signed APK is in the "out" folder.

For another game, replace the www folder and check game.properties. You can also leave the export where
it is: drop its folder on make-apk.bat, or ./make-apk.sh /path/to/that/folder

To install it: copy it to the OUYA (USB stick, download...) and open it there,
or with adb:  adb connect <ouya-ip>:5555  then  adb install -r "out/<name>.apk"

Sounds must be .m4a (RPG Maker MV exports them); the .ogg copies can be deleted.

No plugin to add to your game. Nothing in your export is changed.

Optional files, next to the www folder or inside it:
  ouya_icon.png     732x412, the big tile of the OUYA menu
  ic_launcher.png   small icon (default: the game's icon/icon.png)
When you drop an export folder instead, put a game.properties in that folder:
the one of the pack is only used with the www folder next to it.

TO RELEASE AN UPDATE: new www folder, versionCode + 1, same signing folder.

SIGNING KEY: the first run creates your own release key in the "signing"
folder, and every game you make with this pack uses it. Keep a copy of it and
do not share it.
An update signed with another key cannot replace the installed game: players
would have to uninstall it and lose their saves.
To use your own key, edit signing/keystore.properties.

Source, documentation: https://github.com/RyoSaeba89/RPG-Maker-MV-Ouya-Builder
Licences: see the "licenses" folder.
