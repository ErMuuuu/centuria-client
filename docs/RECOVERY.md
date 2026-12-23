# Help and recovery

Centuria 1.4.0 adds **Help & recovery** to the launcher sidebar and to game-failure recovery actions. Checks run in the background. Select a modpack and choose **Run checks** to refresh the results.

## What is checked

- Launcher Java, selected-account status and temporary-session mode. Account ownership and authentication are verified during sign-in/launch, not by this page.
- Detected RAM and configured game heap, available disk space, and the selected loader/Minecraft combination.
- Whether Centuria's own settings files are readable JSON objects.
- For Fabric packs, basic top-level JAR metadata: unreadable archives, repeated Fabric IDs, another loader's metadata, and explicit single-release Minecraft requirements that differ from the selected version.
- A bounded tail of `logs/latest.log` for common out-of-memory, Java-version, mod-resolution and graphics-initialization signatures.

The mod audit is advisory. It does not resolve dependency ranges, nested mods, transitive dependencies or every loader compatibility rule. It does not block launch, install or delete mods. No known crash signature does not establish that a pack is healthy.

## Local settings history

Before saving a changed Centuria HUD, crosshair, feature, Workshop or profile file, Centuria keeps the previous valid JSON locally. History lives in each pack's `config/.centuria-backups/<filename>/` directory. Identical consecutive snapshots are skipped; at most **10 snapshots per component** are retained. Each eligible file is limited to 256 KiB. The first save has no previous version to preserve.

In **Help & recovery**, choose a pack and component, then **Create backup** or select a dated snapshot and **Restore selected**. Close the pack's game before restoring. The current valid state is backed up first so another restore can undo the change. A damaged current file is retained separately as a bounded `corrupt-*.bin` copy before replacement. Invalid or oversized backup files and symbolic-link paths are refused.

These are local settings snapshots, not a complete modpack backup. They do not include Microsoft sessions, passwords, worlds, resource packs or installed mods. Keep separate world backups. Uninstalling or deleting the pack's data directory also deletes its local history.

## Diagnostic export

**Export summary** lets you choose a local text file. It contains fixed check identifiers, result categories, version/environment categories and numeric counts. It excludes raw logs, local paths, usernames, account identifiers, tokens, server addresses and settings contents. It is not sent anywhere automatically. Check any additional attachments yourself before sharing them.

Game-exit hints are suggestions based on recognizable log signatures; they may not identify the underlying cause. The original game console remains available.

## In-game confirmations

Saved feature changes, crosshair visibility and applied profiles show a brief notification at the top center. Repeated changes to the same item replace the previous notification; only a small bounded queue is retained. Notifications follow the gameplay HUD visibility rules, including F1. A failed feature save leaves the in-memory toggle unchanged and shows a save-failure message.
