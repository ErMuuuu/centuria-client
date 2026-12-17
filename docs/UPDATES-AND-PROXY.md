# Launcher updates and game proxy (1.2.0 development)

## Updates

The launcher checks the public stable GitHub release at startup on a background worker. It does not use the player's GitHub or Microsoft session. Same/older versions, drafts and prereleases are not installed. A network failure leaves play available and exposes Retry through Check for updates.

A newer release exposes **Download and restart**. The user must close Minecraft and finish pending launches first. The launcher downloads only the exact Windows/Linux x86_64 asset from `ErMuuuu/centuria-client`, checks its size, GitHub asset digest and published SHA256SUMS entry, safely extracts it, verifies every FILES.sha256 entry and matching release commit/platform/version, and stages the replacement on the installation's filesystem.

A separate helper uses its own copy of the new bundled JVM, outside both application images. It waits for the old launcher to exit, moves the previous application image to an owned recovery folder, installs the new image, and restarts the native executable at its existing path. The new launcher must acknowledge its window becoming ready within 45 seconds. Otherwise the helper stops only the new launcher, restores the previous image and attempts to restart it. If a filesystem/OS failure prevents recovery, the previous image and diagnostic logs remain in `.centuria-update-*/`; do not delete that directory before recovery. Updates never terminate a game or elevate privileges.

Only the `app` image is replaced. Account metadata, the OS keyring/DPAPI vault, settings, skins, modpacks and worlds remain at the existing launcher data root; the exact data root is passed to the restarted process. Automatic updates refuse a data root inside the app image. The previous image remains available for manual recovery; generated recovery directories consume disk until removed after confirming the updated application works.

Automatic installation is supported for writable portable Windows/Linux x86_64 app images. Development/installDist runs, system-managed read-only installations and the separate NixOS FHS package use the release download page. Distribution-managed installations should use their package manager. Java remains bundled. Update authenticity relies on HTTPS and the publisher's GitHub release/account; checksums detect corruption but are not an independent publisher signature.

**Existing 1.1.0 installations do not contain this updater.** Users must install a release containing it manually once. This development work does not silently change an already downloaded 1.1.0 archive.

## Game proxy

The sidebar has **Game proxy** above its lower shortcuts/account/settings group. Select Off, SOCKS5, SOCKS4/SOCKS4a or HTTP CONNECT and enter a hostname/IP and port. No username or password is requested or stored. Saved settings apply to the next game launch. Corrupt proxy settings stop the launch rather than silently disabling the proxy.

The runtime routes Minecraft server TCP connections, status/pong requests and legacy server-list pings through bounded loopback relays. These use the chosen proxy's real protocol; JVM SOCKS flags alone would not redirect Netty NIO channels. Unsupported proxy authentication or a refused/unavailable proxy closes the game connection, with no direct fallback. Minecraft's server handshake keeps the original hostname and port. Local/integrated-server channels remain native. At most 32 proxy tunnels may be open at once, and unclaimed listeners expire after 15 seconds.

This setting does not affect launcher downloads or Microsoft sign-in. DNS/SRV lookups performed before Minecraft selects a server address remain local; this is not an anonymity guarantee. LAN discovery, mod voice chat/other UDP and third-party mods that create separate networking stacks are outside this setting. SOCKS4 cannot carry IPv6 destinations. HTTP proxies must allow CONNECT to the Minecraft server's port.

The game runtime must be loadable by the selected Fabric/Legacy Fabric pack. A non-Fabric pack with proxy enabled is refused. With proxy enabled, startup also checks that both game-connection and legacy-pinger hooks actually applied, and refuses unsupported adapters rather than allowing an unproxied game. Tests cover Minecraft 1.21.1 gameplay networking; other version adapter checks are described below.

## Verification

- Synthetic protocol peers: anonymous SOCKS5, SOCKS4a and HTTP CONNECT framing, hostname/port, 256 KiB binary payload, client EOF and proxy denial. No public proxy or real server is used.
- Synthetic update checks: numeric versions, stable releases, fixed repository, asset/checksum agreement, missing platform, hostile ZIP paths, modified files, complete-image replacement, failed readiness rollback, update/game launch exclusion and unchanged account/modpack/world bytes.
- Native packaged updater check: the preparation JVM runs from the previous image, then exits; a copied helper JVM installs and restarts the real native launcher. Account metadata, an opaque synthetic vault file, proxy setting, modpack registry and a synthetic world are hash-checked. No real account, keyring secret or existing world is opened. This check runs in Windows/Linux CI.
- Isolated Minecraft 1.21.1 session: actual server-list ping/pong, separate legacy ping bootstrap and native login/disconnect all traverse a local SOCKS5 peer while retaining the original destination/handshake. No Microsoft authentication or external Minecraft server is involved.

Run `:features-runtime:check :launcher:check` for regressions, and `:launcher:checkPackagedUpdater` for native update/restart verification (desktop or Xvfb required). The existing HUD/settings checks remain enabled.

## Interface

![Update controls and proxy entry in the lower sidebar](images/update-proxy-sidebar.png)

![Game proxy type, address and port](images/update-proxy-settings.png)

The proxy form was checked in Turkish with both light and dark themes, including save/reopen, invalid-port rejection and the sidebar at 900×560 content size. Minecraft 1.8.9, 1.21.1 and 26.3 connection/pinger bytecode adapters were checked; only 1.21.1 networking was exercised in a running game.
