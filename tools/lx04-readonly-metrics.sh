#!/system/bin/sh
# Optional local-only sampler for the owner-administered Xiaomi LX04.
# Reads fixed kernel counters and emits only a bounded numeric snapshot.
# Does not accept commands, access audio, change system policy, or listen on the network.
PATH=/system/bin:/system/xbin
export PATH
umask 077
[ "$(getprop ro.product.model)" = LX04 ] || exit 0
[ "$(id -u)" = 0 ] || exit 1

root=/storage/emulated/0/Android/data/local.xiaohe.relay/files
output="$root/lx04-metrics-v1.txt"
lock=/dev/.xiaomi-hermes-metrics-v1
notice=/proc/stat
sensor=/sys/class/thermal/thermal_zone1

counters() {
    read -r tag u n s i w q sq st rest < "$notice" || return 1
    [ "$tag" = cpu ] || return 1
    for v in "$u" "$n" "$s" "$i" "$w" "$q" "$sq" "$st"; do
        case "$v" in ''|*[!0-9]*) return 1;; esac
    done
    total=$((u+n+s+i+w+q+sq+st))
    idle=$((i+w))
}

record() {
    counters || return 1
    [ "$(cat "$sensor/type" 2>/dev/null)" = mtktscpu ] || return 1
    read -r degree < "$sensor/temp" || return 1
    case "$degree" in ''|*[!0-9]*) return 1;; esac
    [ "$degree" -ge 1000 ] && [ "$degree" -le 125000 ] || return 1
    read -r uptime rest < /proc/uptime || return 1
    secs=${uptime%%.*}
    case "$secs" in ''|*[!0-9]*) return 1;; esac
    dt=$((total-prior_total)); di=$((idle-prior_idle))
    prior_total=$total; prior_idle=$idle
    [ "$dt" -gt 0 ] && [ "$dt" -le 1000000 ] && [ "$di" -ge 0 ] && [ "$di" -le "$dt" ] || return 1
    tenths=$(((dt-di)*1000/dt))
    sample="LX04M1 $secs $tenths $degree"
}

if [ "${1:-}" = --check ]; then
    counters || exit 2
    prior_total=$total; prior_idle=$idle
    sleep 1
    record || exit 3
    printf '%s\n' "$sample"
    exit 0
fi
[ "$#" -eq 0 ] || exit 2

# Only one sampler per boot. A restart never deletes another process's lock.
mkdir "$lock" 2>/dev/null || exit 0
trap 'rmdir "$lock" 2>/dev/null' EXIT
trap 'exit 0' HUP INT TERM

# Wait for Android storage; the app chooses its own directory when Device opens.
while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 5; done
while ! counters; do sleep 8; done
prior_total=$total; prior_idle=$idle
while :; do
    sleep 8
    if record && [ -d "$root" ] && [ ! -L "$root" ] && [ ! -L "$output" ]; then
        # Emulated, app-specific storage; publish a complete fresh file atomically.
        tmp=$(mktemp "$root/.lx04-metrics-v1-XXXXXX") || continue
        if ! (umask 022; chmod 0644 "$tmp" && printf '%s\n' "$sample" > "$tmp" && mv -f "$tmp" "$output"); then
            rm -f "$tmp"
        fi
    fi
done
