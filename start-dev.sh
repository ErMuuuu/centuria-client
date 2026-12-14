#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
lib="$root/launcher/build/install/launcher/lib"
launchers=("$lib"/launcher-*.jar)
if [[ ${#launchers[@]} -ne 1 || ! -f ${launchers[0]} ]]; then
    echo 'Development build not found. Run :launcher:installDist first.' >&2
    exit 1
fi
runtime=''
for app in "$root"/launcher/build/jpackage "$root"/launcher/build/jpackage-*; do
    candidate="$app/Centuria Launcher/lib/runtime/bin/java"
    if [[ -x $candidate && ( -z $runtime || $candidate -nt $runtime ) ]]; then runtime=$candidate;fi
done
if [[ -z $runtime ]]; then
    for candidate in "$root"/.tools/jdk-21*/bin/java; do if [[ -x $candidate ]]; then runtime=$candidate;break;fi;done
fi
if [[ -z $runtime ]]; then runtime=java;fi
cd -- "$root"
exec env -u _JPACKAGE_LAUNCHER -u LD_LIBRARY_PATH "$runtime" -Dcenturia.development=true -cp "$lib/*" dev.freebuff.launcher.LauncherBootstrap "$@"
