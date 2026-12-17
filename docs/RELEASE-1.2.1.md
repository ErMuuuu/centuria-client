# Centuria Client 1.2.1

Fixes the startup crash with e4mc introduced by the 1.2.0 game proxy hook.

- Preserve the original Netty `Bootstrap.connect` overload signatures so e4mc's late MixinExtras `@WrapOperation` handler can apply. The crash could happen even when the proxy was off.
- Keep proxy endpoint routing and fail-closed behavior. Disabled-proxy InetAddress/port and unresolved hostname/port stay intact. The shared game runtime is 1.9.1.
- Add a regression that fails on runtime 1.9.0, verifies all three original invoke signatures and executes the transformed bytecode in the JVM.

## Updating

**From 1.2.0:** close Minecraft, then use **Download and restart** in a writable portable Windows/Linux launcher. Restart the game after the launcher updates.

**From 1.1.0 or earlier:** install this version manually once. Those older binaries have no updater. System-managed and separate NixOS FHS installations use manual/package-manager updates.

The existing account data, secure sessions, modpacks, settings, skins and worlds remain at their current data root. No e4mc removal is required. Windows, Linux and separate NixOS x86_64 packages include Java; matching dependency source archives and SHA-256 checksums accompany them. Windows builds remain unsigned.

## Verification scope

An isolated Linux/X11 Minecraft 26.3 / Fabric 0.20.1 session with the performance pack's 47 original mod JARs, including e4mc 6.2.3+modern, reached a stable title screen and exited normally. Only the crash-report assistant was excluded from that test fixture. Minecraft 1.21.1 native server-list status/pong, legacy ping and login/disconnect checks passed through a local SOCKS5 peer. The original Netty signatures were also checked against the 1.8.9, 1.21.1 and 26.3 game classes.

Publication requires Windows/Linux build, proxy/update regressions, native self-update/data-preservation and light/dark startup checks, separate Nix FHS validation, common commit/version metadata and uploaded asset-digest verification. These tests use synthetic identities, not real account sessions, existing worlds or an external e4mc relay. They do not certify every Minecraft/mod/GPU combination or Windows gameplay.

See [cause and regression evidence](E4MC-PROXY-COMPAT.md) and [update/proxy behavior](UPDATES-AND-PROXY.md). No personal account data, raw crash logs, verification fixtures or Minecraft downloads are included.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
