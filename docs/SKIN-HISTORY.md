# Disk-backed skin history

Small static skin cards with previous/next controls appear below the Accounts page's 3D preview. **Select** loads a local draft; uploading still requires **Apply** and its account-name confirmation. Selecting history never uploads a skin or switches accounts by itself.

The current known custom skin and subsequently selected PNGs can be recorded. The service does not retrieve every historical Mojang skin. Each account retains up to 24 distinct images; repeated selection updates model/last-use details. Classic/Slim choices are preserved; old 64×32 images use Classic.

Files live under `skin-history/<uuid>/`: `index.json`, sanitized/validated recovery PNGs and small thumbnails. JSON contains paths, SHA-256 fingerprints, names, models and timestamps, never tokens or base64 image payloads. Original PNG files are never modified or removed by history controls.

Selection first reads and verifies the original file. If it disappeared, rename recovery searches only previously recorded source folders, bounded to 128 entries and about 100 ms. A matching path updates the index. Otherwise a hash-verified recovery copy is used. The whole home directory/disk is never scanned, and a different skin placed at the old path does not silently replace the original history image.

The history service does not retain full images/PNG bytes in a RAM cache. Only the visible page's maximum three static thumbnails are loaded, with two cards in narrow layouts; hiding Accounts releases their ImageViews. Cached disk thumbnails avoid repeated 3D rendering. Reads, validation, recovery and initial thumbnail generation run off the UI thread. The active large preview and current draft retain their normal rendering memory.

**Settings → Privacy** can disable new recording without deleting existing history. Clear History requires an account-name confirmation and removes only that account's Centuria copies/thumbnails/index, preserving original PNGs and the live game skin. In-flight jobs cannot immediately recreate cleared history; explicitly choosing a new PNG permits a new record only when recording is enabled.

Normal sign-out preserves reusable history. The separate **Remove account and local skin data** action confirms before removing local credentials, the account entry and its history. Other accounts, originals, worlds and packs remain intact. These controls were not run against real user data during preparation.

## Historical validation

20 file/history checks covered rename recovery, deleted/replaced originals, corrupt copies, account isolation, limits and traversal. Fifteen UI checks covered paging, recovery selection, upload confirmation, model, visible-image limits and hiding the page. The existing 52 studio, 35 skin-service and 23 HTTP/session checks also passed.

Tests used temporary files and synthetic accounts without a live upload. One local deleted-file recovery took about 0.13 seconds; hardware/filesystem speed varies. Evidence under `verification/skin-history/` is local and excluded from public source/releases.
