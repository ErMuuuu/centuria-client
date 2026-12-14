#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)
shopt -s nullglob
packages=("$root"/packaging/arch/*.pkg.tar.zst)
(( ${#packages[@]} > 0 )) || { echo 'No Arch package found' >&2; exit 1; }
staging=$(mktemp -d)
trap 'rm -rf -- "$staging"' EXIT
for package in "${packages[@]}"; do
    target="$staging/$(basename "$package")"
    mkdir "$target"
    bsdtar -xf "$package" -C "$target"
    test -x "$target/usr/bin/centuria-client"
    test -x "$target/opt/centuria-client/bin/Centuria Launcher"
    test -x "$target/opt/centuria-client/lib/runtime/bin/java"
    test -s "$target/usr/share/pixmaps/centuria-client.png"
    test -s "$target/usr/share/licenses/centuria-client/LICENSE"
    test -s "$target/opt/centuria-client/licenses/THIRD-PARTY-NOTICES.txt"
    desktop-file-validate "$target/usr/share/applications/centuria-client.desktop"
done
