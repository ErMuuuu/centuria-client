#!/usr/bin/env bash
# Run as your normal desktop user; sudo is used only for pacman.
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)
if (( EUID == 0 )); then
    echo 'Run this script as a regular user, without sudo.' >&2
    exit 1
fi
for tool in pacman sudo; do
    command -v "$tool" >/dev/null || { echo "Required command not found: $tool" >&2; exit 1; }
done
printf '\nInstalling build and validation dependencies...\n'
sudo pacman -S --needed base-devel git jdk21-openjdk python namcap desktop-file-utils
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
export PATH="$JAVA_HOME/bin:$PATH"
cd "$root"
printf '\nBuilding the package from the current working tree...\n'
bash tools/build-arch.sh --force
printf '\nValidating package contents...\n'
bash tools/check-arch-package.sh
# Query makepkg for the exact version built, avoiding older package files.
cd "$root/packaging/arch"
mapfile -t packages < <(makepkg --packagelist)
(( ${#packages[@]} > 0 )) || { echo 'No package found.' >&2; exit 1; }
for package in "${packages[@]}"; do
    test -f "$package" || { echo "Package not found: $package" >&2; exit 1; }
done
printf '\nRunning namcap...\n'
bash "$root/tools/check-arch-namcap.sh" "${packages[@]}"
printf '\nInstalling the package...\n'
sudo pacman -U "${packages[@]}"
printf '\nInstallation complete. Open Centuria Client from the application menu or run centuria-client.\n'
