# In-game Skin Studio — Centuria 1.4.1

Available in Centuria 1.4.1 (runtime 1.12.0). Earlier releases use the launcher shortcut.

Open the pause menu and choose **Change skin · Skin Studio** below the character. Skin Studio now opens inside Minecraft. The launcher may be closed after launching the game.

1. Choose a local PNG: **64×64** or legacy **64×32**, at most **1 MB**.
2. Choose **Classic** or **Slim**. Legacy images require Classic.
3. Inspect the selected file on the textured 3D model; use the arrows to rotate it.
4. Choose **Apply to account** to upload it to the active Minecraft account. Selecting a file or model does not upload anything.

The existing game session is used in memory. No launcher account/session file is read or written, no password is requested, and no Microsoft refresh token is copied into the mod. Before uploading, the official Minecraft profile must match the game's session UUID. Authentication is sent only to the fixed official Minecraft HTTPS profile/skin endpoint, with redirects disabled. An expired session requires signing in again and restarting the game.

PNG dimensions and chunks are checked before decoding. Images are re-encoded without ancillary metadata before upload. Uploads and file selection run on background workers; duplicate operations and closing during an operation are disabled. Errors use fixed messages rather than raw server bodies or tokens. The selected valid draft survives a cancelled file picker or an invalid replacement file. Drafts are kept only for the lifetime of this screen.

A successful account change may require leaving and rejoining the server before Minecraft/server skin caches show the new appearance. The selected-file preview is independent of that cache.

## Validation

`SkinStudioCheck` runs from `:features-runtime:check` without a Minecraft window. It covers dimensions/size/corruption/metadata, legacy normalization, 3D model geometry and responsive layout, session mapping, identity/session-change guards, multipart encoding, fixed HTTPS targets, redirect refusal, error statuses and response bounds using fake connections. It never changes a real account.

Native Minecraft 1.21.1 and 26.3 checks use isolated test worlds, a synthetic game identity and no launcher bridge. Upload responses are simulated; real Microsoft-account mutation is not part of the automated tests. Interactive windows are confined to workspace 10 on the development machine.
