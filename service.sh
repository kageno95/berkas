#!/system/bin/sh

module_dir=${0%/*}
umask 077
mkdir -p "$module_dir/.state" || exit 1
exec sh "$module_dir/patch.sh" service >> "$module_dir/.state/service.log" 2>&1