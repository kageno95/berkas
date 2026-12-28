#!/system/bin/sh
# =====================================================
# monitor.sh - Monitor MLBB Power Mode
# =====================================================

MODDIR="${0%/*}"
export MODDIR

LOG="$MODDIR/monitor.log"
BASE="/storage/emulated/0/Android/data/com.mobile.legends"

log() {
    echo "[$(date '+%F %T')] $1" >> "$LOG"
}

pkg="$({ pm list packages --user 0 -3; cmd package list packages --user 0 -3; } 2>/dev/null \
  | grep -iE 'mobile.*legends|legends.*mobile' \
  | sed 's/package://' | sort -u \
  | while read -r p; do
      f="$(cmd package path "$p" 2>/dev/null | head -n1 | cut -d: -f2)"
      [ -n "$f" ] && grep -aqm1 'Theme.Games.Transparent' "$f" && echo "$p" && break
    done)"

if [ -z "$pkg" ]; then
    log "MLBB package tidak ditemukan"
    exit 1
fi

log "Package terdeteksi: $pkg"

last=""
while :; do
    fg="$(dumpsys SurfaceFlinger 2>/dev/null | grep Output)"
    pids="$(pidof "$pkg" 2>/dev/null)"
    act=0

    echo "$fg" | grep -Eqi "$pkg" && act=1
    for x in $pids; do
        [ -r "/proc/$x/cmdline" ] && grep -aq "$pkg" "/proc/$x/cmdline" && act=1
    done

    if [ "$act" -eq 1 ]; then
        s="Running"
    else
        s="Not Running"
    fi

    if [ "$s" != "$last" ]; then
        last="$s"
        if [ "$s" = "Running" ]; then
            cmd power set-mode 0 2>/dev/null
            cmd notification post -t CMD-TWEAK sosp "Running" 2>/dev/null
            log "MLBB Running → power mode 0"
        else
            cmd power set-mode 1 2>/dev/null
            cmd notification post -t CMD-TWEAK sosp "Not Running" 2>/dev/null
            log "MLBB Not Running → power mode 1"
        fi
    fi

    sleep 2
done