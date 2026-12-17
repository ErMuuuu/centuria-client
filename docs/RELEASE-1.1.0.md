# Centuria Client 1.1.0

An editable in-game HUD, a Client Features quick panel, a simpler pause menu and native Minecraft title/settings layout.

## Changes

- Drag FPS, left/right CPS, ping and keystrokes HUD widgets. Set size, opacity and visibility independently; settings are saved per pack. Right Shift opens Client Features, including the HUD editor.
- Add Client Features to the lower left of the pause menu, beside GitHub and offline update history. Keep the three native central actions, white Centuria logo, live player preview and launcher Skin Studio shortcut.
- Keep Minecraft's original title screen. Settings use translucent black controls while Minecraft retains ownership of layout, resizing, difficulty, lock confirmation and other callbacks.
- Remove the extra Game settings panel/heading and the cached reflow that allowed controls to overlap after maximizing, fullscreen changes or GUI-scale changes.
- Add cross-platform HUD persistence and settings resize checks, local bridge checks and a synthetic native Windows DPAPI regression check to release validation.

## Downloads

- Windows x86_64 portable ZIP, with Java included.
- Linux x86_64 portable archive, with Java included.
- Separate NixOS x86_64 compatibility archive using the pinned Nix FHS runtime.
- Matching dependency source archives and SHA-256 checksums alongside the binaries.

Extract the entire archive before starting. Restart both launcher and Minecraft after updating so the current in-game runtime is installed. Existing worlds, packs and account metadata are not included in these archives.

## Verification scope and requirements

Publication is gated on successful Windows packaging/native DPAPI/HUD/settings checks and packaged light/dark launcher startup, Linux build/regression/startup checks, separate Nix FHS validation, matching commit/version metadata and verification of uploaded asset digests.

Local development checks use synthetic profiles and isolated Minecraft 1.21.1 worlds. They cover HUD input/persistence, quick-panel navigation and native settings behavior during resize/fullscreen/GUI-scale changes. This does not establish real-account Microsoft sign-in, a Windows gameplay session, every Minecraft/mod/GPU combination or a booted NixOS desktop. 26.3 adapters were checked against game API signatures; this change was not played on every supported version. The legacy 1.8.9 path retains its existing HUD/GUI behavior.

Linux account storage requires libsecret and a running, unlocked Secret Service keyring. Windows uses current-user DPAPI. No account credentials, game files, personal logs or verification worlds are supplied. Playing requires the user's valid Minecraft: Java Edition entitlement and Microsoft sign-in. The Windows build is unsigned.

Original Centuria code/assets remain MIT licensed; third-party components retain their own licenses. See the bundled legal documents and dependency notices.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
