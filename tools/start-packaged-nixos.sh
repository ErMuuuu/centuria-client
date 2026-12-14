#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
mode=()
if [[ ${1:-} == --check || ${1:-} == --install-shortcuts ]]; then
    mode=("$1")
    shift
fi
exec bash "$root/nixos/run.sh" "${mode[@]}" "$root" "$@"
