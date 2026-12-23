#!/bin/sh
# Put your export's www folder next to this file and run ./make-apk.sh (or ./make-apk.sh /path/to/your/export)
here=$(cd "$(dirname "$0")" && pwd)
# accents in the game title or in the path, whatever the system language
case "${LC_ALL:-${LC_CTYPE:-$LANG}}" in *[Uu][Tt][Ff]*) ;; *) export LC_ALL=C.UTF-8 ;; esac
exec "$here/runtime/bin/java" -cp "$here/lib/make-apk.jar:$here/lib/apksig.jar" MakeApk "${1:-}" "$here"
