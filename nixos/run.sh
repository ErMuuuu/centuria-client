#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
if ! command -v nix >/dev/null 2>&1; then
    echo 'Nix is required. Run this package on a NixOS desktop with Nix available.' >&2
    exit 1
fi
# Explicit path: prevents parent Git discovery and copying unrelated workspace files.
# Percent-encode bytes so spaces, Turkish names, # and ? remain filesystem paths.
encode_path() {
    local LC_ALL=C value=$1 encoded='' char hex i
    for ((i=0;i<${#value};i++)); do
        char=${value:i:1}
        case $char in
            [a-zA-Z0-9/._~-]) encoded+=$char ;;
            *) printf -v hex '%%%02X' "'$char"; encoded+=$hex ;;
        esac
    done
    printf '%s' "$encoded"
}
exec nix --extra-experimental-features 'nix-command flakes' run --no-write-lock-file "path:$(encode_path "$root")" -- "$@"
