#!/bin/sh
# RPG Maker MV -> OUYA: makes a signed APK of your game. Put these next to this file, then run ./make-apk.sh
#   www/             NEEDED. The folder made by RPG Maker MV: File > Deployment > Web browsers
#   banner.png       big picture of the game in the OUYA menu, PNG 732x412 (without it: a plain "MV" picture)
#   icon.png         small icon, PNG 192x192 (without it: the project's icon, www/icon/icon.png)
# It then asks the name, version, build number and package name of your game. The answers are already filled in:
# press Enter. They are kept in settings/ for your next update.
# Music and sounds come from www/audio and must be .m4a (.rpgmvm if encrypted), which RPG Maker MV exports.
# The APK goes to out/, your signing key to signing/ (keep a copy of that folder and of settings/!).
# ./make-apk.sh /path/to/export  works too: the pictures are then read from that folder.
here=$(cd "$(dirname "$0")" && pwd)
# accents in the game title or in the path, whatever the system language
case "${LC_ALL:-${LC_CTYPE:-$LANG}}" in *[Uu][Tt][Ff]*) ;; *) export LC_ALL=C.UTF-8 ;; esac
exec "$here/runtime/bin/java" -cp "$here/lib/make-apk.jar:$here/lib/apksig.jar" MakeApk "${1:-}" "$here"
