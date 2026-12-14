# Arch Linux / CachyOS

## Build and install

```sh
sudo pacman -S --needed base-devel git jdk21-openjdk python
bash tools/build-arch.sh
sudo pacman -U packaging/arch/centuria-client-*.pkg.tar.zst
```

Run the script as a regular user. It creates a temporary source archive from
tracked files and new files that are not ignored, including uncommitted fixes.
Keep private files excluded through Git ignore rules. Package versions include
the upstream version, commit count and Git hash, with a `.dirty` suffix for
local changes.

Running PKGBUILD directly with `makepkg` fetches the latest upstream `main`
branch without pinning a commit. Avoid `--holdver` when updating. Internet
access is required to download Gradle dependencies during the build.

## Usage and removal

Select Centuria Client in the application menu or run `centuria-client`.
The application and bundled Java runtime are installed in `/opt/centuria-client`.
You do not need to change the system's default Java environment.

Secure account storage requires a running Secret Service provider in your
session, such as GNOME Keyring or a compatible KWallet configuration.

```sh
sudo pacman -R centuria-client
```

Removing the package preserves games, modpacks and settings in your home directory.

## Validation

```sh
sudo pacman -S --needed namcap desktop-file-utils
bash tools/check-arch-package.sh
namcap packaging/arch/PKGBUILD packaging/arch/*.pkg.tar.zst
```

GitHub Actions builds the PR checkout as a regular user in an Arch container,
checks package contents and the desktop entry, and fails on namcap errors.
The package and namcap report are available as workflow artifacts. These checks
do not test Microsoft sign-in or game launches. Only Linux x86_64 is supported.

## One-step local installation

Run from the repository root as a regular user:

```sh
bash tools/install-arch-local.sh
```

The script installs the required tools using pacman, builds the current working
tree, validates the package, runs namcap and installs it using `pacman -U`.
Sudo credentials and pacman confirmations are requested in your terminal.
The application is not launched automatically; run `centuria-client` afterward.

The shared `tools/check-arch-namcap.sh` helper retains the complete namcap report.
It accepts two known diagnostics for this standalone jpackage layout: native
files under `/opt`, and the absence of a system `java-runtime` dependency because
Java is bundled privately. It fails on every other namcap error. Warnings remain
visible for review; the package does not register itself as a system Java provider.
