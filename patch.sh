#!/system/bin/sh
# =====================================================
# patch.sh - Entry point plugin (pure shell)
# =====================================================

module_dir=${0%/*}
[ -z "$module_dir" ] && module_dir="."

shared="${AXERONDIR:-/data/user_de/0/com.android.shell/axeron}/.cheos-drone"
umask 077

mkdir -p "$module_dir/.state" || exit 1
mkdir -p "$shared" 2>/dev/null

. "$module_dir/drone_shell.sh" || {
    echo "drone_shell.sh tidak ditemukan" >&2
    exit 1
}

case "$1" in
    select)
        if [ -z "$2" ] || ! echo "$2" | grep -qE '^[1-5]$'; then
            echo "Pilihan Drone tidak valid." >&2
            exit 1
        fi
        do_select "$2"
        ;;
    off)
        do_off
        ;;
    status)
        do_status
        ;;
    service)
        do_service
        ;;
    clear-cache|clearcache)
        do_clear_cache
        ;;
    notify)
        N_MODE=$(do_status | head -n 1)
        N_VARIANT=$(do_status | sed -n '2p')
        N_DEADLINE=$(do_status | sed -n '4p')
        notify_update "$N_MODE" "$N_VARIANT" "$N_DEADLINE"
        echo "Notifikasi diperbarui"
        ;;
    *)
        echo "Usage: patch.sh {select N|off|status|service|clear-cache|notify}" >&2
        exit 1
        ;;
esac