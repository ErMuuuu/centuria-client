# Centuria Client 1.2.0

Startup update checks, verified download/restart updates and optional game-server proxy settings.

- Check for a new stable release at startup. **Download and restart** verifies the platform archive and files, replaces only the application image and restarts it. The previous image is restored if the new launcher fails its startup acknowledgement.
- Keep the existing account data, secure sessions, modpacks, settings and worlds. Wait for games and launches to finish before installing an update.
- Add Game proxy above the sidebar's lower options: Off, SOCKS5, SOCKS4/SOCKS4a and HTTP CONNECT, with address and port. The setting applies to the next game launch and routes Minecraft server TCP and server-list pings. There is no direct fallback on proxy failure.
- Add synthetic protocol/update/rollback checks and a native packaged self-update test to Windows and Linux CI.

The updater is available in writable portable Windows/Linux x86_64 app images. Development, system-managed and separate NixOS FHS installs use manual/package-manager updates. Version 1.1.0 users must manually install an updater-enabled version once. Proxy settings do not route sign-in, launcher downloads, local DNS/SRV, LAN discovery or mod UDP traffic; supported Fabric/Legacy Fabric runtime hooks are required. No proxy authentication is requested.

Windows and Linux CI passed native application replacement/restart, unchanged synthetic user-data checks, proxy/update regressions and light/dark packaged startup. Publication also requires separate Nix FHS validation and verification of all uploaded file digests.

See [update/proxy behavior and validation scope](UPDATES-AND-PROXY.md). Windows builds remain unsigned. No personal accounts, credentials, worlds, verification data or Minecraft downloads are included.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
