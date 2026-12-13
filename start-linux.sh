#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")"
latest=''
for directory in launcher/build/jpackage launcher/build/jpackage-*; do
    if [[ -x "$directory/Centuria Launcher/bin/Centuria Launcher" && ( -z $latest || $directory -nt $latest ) ]]; then
        latest=$directory
    fi
done
dev_jar="launcher/build/install/launcher/lib/launcher-1.0.0.jar"
if [[ -x start-dev.sh && -f $dev_jar && ( -z $latest || $dev_jar -nt "$latest/Centuria Launcher/lib/app/launcher-1.0.0.jar" ) ]]; then
    exec ./start-dev.sh "$@"
fi
if [[ -n $latest ]]; then
    exec "$latest/Centuria Launcher/bin/Centuria Launcher" "$@"
fi
echo 'Linux paketi henüz yok. Önce ./tools/build-linux.sh çalıştır.' >&2
exit 1
