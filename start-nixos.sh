#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
if [[ $# -lt 1 ]]; then
    echo 'Usage: ./start-nixos.sh [--check|--install-shortcuts] /absolute/path/to/extracted/Centuria [launcher arguments]' >&2
    exit 2
fi
exec bash "$root/nixos/run.sh" "$@"
