# Centuria Client 1.4.1

## Skin Studio inside Minecraft

The **Change skin · Skin Studio** button in the pause menu now opens an in-game editor. The launcher can remain closed after Minecraft starts.

- Select a **64×64** or legacy **64×32** PNG (up to **1 MB**), choose **Classic/Slim**, and rotate the textured **3D preview**. Legacy images use Classic.
- Choose **Apply to account** to change the skin through the running game's Minecraft session. The official profile must match that session before uploading. No launcher account file, password or refresh token is required or copied into the mod.
- Keep the previous valid draft if file selection is cancelled or a replacement PNG is invalid. Selection and upload run in the background, with duplicate operations locked and clear session/network/error feedback.
- Validate PNG dimensions/chunks and strip ancillary metadata before upload. Requests use fixed official HTTPS profile/skin endpoints, bounded responses, timeouts and no redirects. Tokens and raw server errors are not written to logs.

An expired game session requires signing in again and restarting the game. A successful skin change can require rejoining the server before cached appearances update. Selecting a file or preview model never uploads automatically. The launcher Skin Studio remains available separately.

[Skin Studio details](https://github.com/ErMuuuu/centuria-client/blob/main/docs/IN-GAME-SKIN-STUDIO.md)

## Packages and updating

Windows x64, Linux x86_64 and NixOS x86_64 packages include Java. Use **Download & restart** in the launcher, or extract the new portable package separately. Keep the existing Centuria data directory to retain accounts, modpacks, worlds and settings history. Restart Minecraft to load runtime **1.12.0**.

Windows packages remain unsigned. NixOS uses its separate runtime archive. Matching dependency sources and `SHA256SUMS.txt` accompany the release.

## Validation

- **133 new automated checks** cover PNG validation/metadata, Classic/Slim and 3D geometry, responsive layout, session mappings, profile/account-change guards, multipart upload, official HTTPS targets, redirects, status handling and response bounds using fake connections.
- Native **Minecraft 1.21.1 and 26.3** checks exercised the pause-menu entry, PNG preview/model changes, invalid-file recovery, asynchronous simulated uploads and returning to the pause menu without a launcher bridge. Minecraft 1.21.1 additionally covered compact layouts and a real file-picker cancellation. All local GUI tests ran in workspace 10 with isolated worlds and a synthetic identity.
- The publication workflow requires Windows/Linux launcher and runtime regressions, native updater/data-preservation checks, desktop registration, packaged light/dark startup and NixOS runtime checks.

Automated tests do not change a real Microsoft account: live skin mutation was simulated. CI does not establish compatibility with every modpack, driver or consumer Windows desktop.
