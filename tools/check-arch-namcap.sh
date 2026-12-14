#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)
if (( $# == 0 )); then
    shopt -s nullglob
    set -- "$root"/packaging/arch/*.pkg.tar.zst
fi
(( $# > 0 )) || { echo 'No Arch package found' >&2; exit 1; }
report="$root/packaging/arch/namcap.log"
namcap "$root/packaging/arch/PKGBUILD" "$@" | tee "$report"
python3 - "$report" <<'PY'
from pathlib import Path
import sys
errors = []
for line in Path(sys.argv[1]).read_text().splitlines():
    if ' E: ' not in line:
        continue
    message = line.split(' E: ', 1)[1]
    # jpackage keeps a private native launcher and runtime together in /opt.
    # The runtime is intentionally not registered as a system Java provider.
    if message == "ELF files outside of a valid path ('opt/').":
        print('Known bundled-app layout diagnostic: ' + line)
    elif message.startswith('Dependency java-runtime detected and not included (found class files '):
        print('Known bundled-runtime diagnostic: ' + line)
    else:
        errors.append(line)
if errors:
    print('Unexpected namcap errors:\n' + '\n'.join(errors), file=sys.stderr)
    sys.exit(1)
PY
