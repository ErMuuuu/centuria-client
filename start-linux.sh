#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")"
latest=''
for directory in launcher/build/jpackage launcher/build/jpackage-*; do
    if [[ -x "$directory/Centuria Launcher/bin/Centuria Launcher" && ( -z $latest || $directory -nt $latest ) ]]; then
        latest=$directory
    fi
done
dev_jars=(launcher/build/install/launcher/lib/launcher-*.jar)
dev_jar=${dev_jars[0]}
packaged_jars=("$latest"/Centuria\ Launcher/lib/app/launcher-*.jar)
packaged_jar=${packaged_jars[0]}
if [[ -x start-dev.sh && -f $dev_jar && ( -z $latest || $dev_jar -nt "$packaged_jar" ) ]]; then
    exec ./start-dev.sh "$@"
fi
if [[ -n $latest ]]; then
    exec "$latest/Centuria Launcher/bin/Centuria Launcher" "$@"
fi
echo 'Linux package not found. Run ./tools/build-linux.sh first.' >&2
exit 1
