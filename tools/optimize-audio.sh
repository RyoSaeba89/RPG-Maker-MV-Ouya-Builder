#!/bin/sh
# ============================================================
#  OUYA audio optimizer — needs ffmpeg in PATH
#  Usage: ./optimize-audio.sh path/to/your/game/audio
#
#  SE / ME / BGS are decoded ENTIRELY into RAM by the engine:
#  mono 22.05 kHz cuts that memory by 4x with no audible loss
#  on TV speakers. BGM is streamed, so it just gets a sane
#  bitrate. Re-encodes in place (make a backup first!).
# ============================================================
set -e
command -v ffmpeg >/dev/null || { echo "[ERROR] ffmpeg not found in PATH"; exit 1; }
AUDIO="${1:?Usage: $0 path/to/game/audio}"
[ -d "$AUDIO" ] || { echo "[ERROR] Folder not found: $AUDIO"; exit 1; }

for d in se me bgs; do
    [ -d "$AUDIO/$d" ] || continue
    echo "=== $d: mono 22.05kHz ==="
    for f in "$AUDIO/$d"/*.ogg; do
        [ -e "$f" ] || continue
        ffmpeg -v error -y -i "$f" -ac 1 -ar 22050 -c:a libvorbis -q:a 3 "$f.tmp.ogg" && mv "$f.tmp.ogg" "$f"
        echo "  $(basename "$f")"
    done
done

if [ -d "$AUDIO/bgm" ]; then
    echo "=== bgm: stereo 44.1kHz q4 ==="
    for f in "$AUDIO/bgm"/*.ogg; do
        [ -e "$f" ] || continue
        ffmpeg -v error -y -i "$f" -ar 44100 -c:a libvorbis -q:a 4 "$f.tmp.ogg" && mv "$f.tmp.ogg" "$f"
        echo "  $(basename "$f")"
    done
fi

echo
echo "[OK] Done. If you use OuyaAudioFix's 'Force OGG' (default), you can now"
echo "     DELETE every .m4a file from the audio folders as well."
