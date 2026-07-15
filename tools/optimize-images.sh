#!/bin/sh
# ============================================================
#  OUYA image optimizer — needs pngquant in PATH
#  (https://pngquant.org — free, offline TinyPNG equivalent)
#  Usage: ./optimize-images.sh path/to/your/game/img
#
#  Quantizes every PNG to 8-bit palette (60-80% smaller with
#  no visible loss). Re-encodes in place (make a backup!).
# ============================================================
set -e
command -v pngquant >/dev/null || { echo "[ERROR] pngquant not found in PATH — get it at https://pngquant.org"; exit 1; }
IMG="${1:?Usage: $0 path/to/game/img}"
[ -d "$IMG" ] || { echo "[ERROR] Folder not found: $IMG"; exit 1; }

find "$IMG" -name '*.png' | while read -r f; do
    pngquant --force --skip-if-larger --speed 1 --ext .png "$f" 2>/dev/null || true
    echo "  $(basename "$f")"
done
echo
echo "[OK] Done."
