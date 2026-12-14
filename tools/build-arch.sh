#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)
if ! command -v makepkg >/dev/null 2>&1; then
    echo 'Arch Linux/CachyOS and base-devel are required.' >&2
    exit 1
fi
if (( EUID == 0 )); then
    echo 'Run makepkg as a regular user.' >&2
    exit 1
fi
# Package the current working tree rather than fetching upstream main.
staging=$(mktemp -d)
trap 'rm -rf -- "$staging"' EXIT
mkdir "$staging/centuria"
python3 - "$root" "$staging/centuria" <<'PYTHON'
from pathlib import Path
import shutil, subprocess, sys
root, target = map(Path, sys.argv[1:])
files = subprocess.check_output(['git', 'ls-files', '-z', '--cached', '--others', '--exclude-standard'], cwd=root).split(b'\0')
for entry in set(files):
    if not entry:
        continue
    relative = Path(entry.decode())
    source = root / relative
    if source.is_file():
        destination = target / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(source, destination)
version = next(line.split('=', 1)[1] for line in (root / 'gradle.properties').read_text().splitlines() if line.startswith('version='))
count = subprocess.check_output(['git', 'rev-list', '--count', 'HEAD'], cwd=root, text=True).strip()
commit = subprocess.check_output(['git', 'rev-parse', '--short', 'HEAD'], cwd=root, text=True).strip()
dirty = bool(subprocess.check_output(['git', 'status', '--porcelain'], cwd=root))
(target / '.centuria-package-version').write_text(f'{version}.r{count}.g{commit}' + ('.dirty' if dirty else '') + '\n')
PYTHON
tar -czf "$staging/centuria-local.tar.gz" -C "$staging" centuria
# makepkg resolves local sources through its source directory by basename.
# Keep the archive next to PKGBUILD so retrieval works with default SRCDEST.
cp -- "$staging/centuria-local.tar.gz" "$root/packaging/arch/centuria-local.tar.gz"
export CENTURIA_SOURCE_ARCHIVE='centuria-local.tar.gz'
cd "$root/packaging/arch"
makepkg --syncdeps --cleanbuild --clean --config /etc/makepkg.conf "$@"
