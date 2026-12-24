#!/bin/bash
# Checks the questions of make-apk with small fake games. Usage: pack/test-make-apk.sh (after pack/make-pack.sh)
set -e
cd "$(dirname "$0")/build"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"; HOME_DIR=$T; command -v cygpath >/dev/null && HOME_DIR=$(cygpath -m "$T")
case "$(uname)" in MINGW*|MSYS*) SEP=";" ;; *) SEP=":" ;; esac
mkdir -p "$T/lib" "$T/www/data" "$T/www/js" "$T/signing"
cp ${TEMPLATE:-../../app/build/outputs/apk/release/app-release-unsigned.apk} "$T/lib/template.apk"
echo '<script type="text/javascript" src="js/main.js"></script>' > "$T/www/index.html"
game() { printf '{"gameTitle":"%s"}' "$1" > "$T/www/data/System.json"; }
run() { printf "$1" | MVOUYA_ASK=1 "$JAVA" -Dsun.stdout.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp "make-apk.jar${SEP}dl/apksig.jar" MakeApk "" "$HOME_DIR" > "$T/log" 2>&1 || { cat "$T/log"; return 1; }; }
has() { grep -qxF -- "$2" "$T/settings/$1.properties" || { echo "FAILED: $1 has no $2"; cat "$T/log" "$T/settings/"*; exit 1; }; }
said() { grep -qF -- "$1" "$T/log" || { echo "FAILED: not said: $1"; cat "$T/log"; exit 1; }; }

game "Été Quest"
run '\n\n\n\ny\n';                      has com.mvouya.getequest versionCode=1; has com.mvouya.getequest versionName=1.0
run '\n\n\n\ny\n';                      has com.mvouya.getequest versionCode=2; has com.mvouya.getequest versionName=1.1; said "WELCOME BACK"
run '\n2.9\n1\nabc\n7\nmy game\n\ny\n'; has com.mvouya.getequest versionCode=7; has com.mvouya.getequest versionName=2.9; said "2 or more"; said "without spaces"
run '\n\n\n\nn\nNew name\n\n\n\ny\n';   has com.mvouya.getequest versionCode=8; has com.mvouya.getequest versionName=2.10; has com.mvouya.getequest "appName=New name"
run '\n\n\ncom.a.b\nn\n\ny\n';          has com.mvouya.getequest versionCode=9; [ ! -f "$T/settings/com.a.b.properties" ]
game "Other"                            # another game: its own numbers, and not the package of the first one
run '\n\n\n\ncom.mvouya.getequest\ncom.a.other\ny\n'; has com.a.other versionCode=1; said "already used by your game"; has com.mvouya.getequest versionCode=9
game "Other 2"                          # new title of a known game
run '1\n\n\n\n\ny\n';                   has com.a.other versionCode=2
game '\u65e5\u672c'               # no latin letter in the title
run '\n\n\n\n\ny\n';                    ls "$T/settings" | grep -q '^com\.mvouya\.game[0-9a-f]*\.properties$'
rm -r "$T/settings"; game "Old"; printf 'versionName=3.1\nversionCode=5\npackageId=com.old.game\n' > "$T/game.properties"   # pack 2.0 or 2.1
run '\n\n\n\ny\n';                      has com.old.game versionCode=5; has com.old.game versionName=3.1
echo "OK: $(ls "$T/out" | wc -l) APK names, all answers as expected"
