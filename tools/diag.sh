#!/system/bin/sh
# OUYA perf sampler (run as root, see docs/TECHNICAL.md §5): N one-second samples of CPU/GPU/EMC/RAM/temp + per-thread CPU (top).
PKG=${1:?usage: sh diag.sh <package.id> [seconds]}; N=${2:-120}; OUT=/data/local/tmp/diag.txt
PID=$(pidof $PKG | cut -d' ' -f1)
{ echo "## start $(date) pids=$(pidof $PKG)"; ps | grep -E "$PKG|PID"; dumpsys meminfo $PKG; } > $OUT
i=0
while [ $i -lt $N ]; do
  echo "## T $(date +%s)" >> $OUT
  grep '^cpu' /proc/stat >> $OUT
  echo "CLK cpu=$(cat /d/clock/cpu/rate) cpu_lp=$(cat /d/clock/cpu_lp/rate) 3d=$(cat /d/clock/3d/rate) emc=$(cat /d/clock/emc/rate) online=$(cat /sys/devices/system/cpu/online)" >> $OUT
  echo "GPU sync3d=$(grep '(3d)' /d/tegra_host/status | head -1 | sed 's/.*min \([0-9]*\).*/\1/') emcact=$(cat /d/tegra_actmon/emc/avg_activity) temp=$(cat /sys/class/thermal/thermal_zone0/temp 2>/dev/null)" >> $OUT
  grep -E '^(MemFree|Cached):' /proc/meminfo | tr '\n' ' ' >> $OUT; echo >> $OUT
  top -t -n 1 -d 1 -m 12 | grep -v '^$' | tail -13 >> $OUT
  i=$((i+1))
done
{ echo "## end $(date)"; dumpsys meminfo $PKG; } >> $OUT
