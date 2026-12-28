#!/system/bin/sh
module_dir=${0%/*}

while :; do
    clear 2>/dev/null
    echo "======================================"
    echo "  CHEOS DRONE PATCH - STATUS"
    echo "======================================"
    sh "$module_dir/patch.sh" status
    echo "======================================"
    echo ""
    echo "  [1] Select X1  [2] Select X2  [3] Select X3"
    echo "  [4] Select X4  [5] Select X5  [6] Status"
    echo "  [7] OFF        [8] Clear Cache [9] Notif"
    echo "  [0] Keluar"
    echo ""
    printf "  Pilih: "
    read -r MENU

    case "$MENU" in
        1|2|3|4|5) echo ""; sh "$module_dir/patch.sh" select "$MENU" ;;
        6) echo ""; sh "$module_dir/patch.sh" status ;;
        7) echo ""; sh "$module_dir/patch.sh" off ;;
        8) echo ""; sh "$module_dir/patch.sh" clear-cache ;;
        9) echo ""; sh "$module_dir/patch.sh" notify ;;
        0) exit 0 ;;
        *) echo "Pilihan tidak valid."; sleep 1 ;;
    esac
    echo ""
    printf "Tekan ENTER..."
    read -r _
done