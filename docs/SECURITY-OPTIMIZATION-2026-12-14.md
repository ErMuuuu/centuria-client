# Security and resource review — 14 December 2026

This review covers Centuria's launcher source and a local Linux 1.0.1 candidate. It uses synthetic accounts, isolated directories and loopback HTTP fixtures. It is not an independent penetration test, a real Microsoft sign-in, an FPS benchmark or certification of all supported platforms. Local tests, raw logs and backups remain excluded from public source.

## Network and download safety

The shared HTTP helper previously allowed unbounded in-memory response bodies and reused a predictable download staging filename. It now applies byte limits to metadata (16 MiB), ordinary image requests (4 MiB), optional bounded artwork requests (up to 16 MiB) and disk downloads (at most 4 GiB). Callers can request smaller download limits. A deadline covers the complete response body; cancellation closes the owned output stream and cancels the subscription. One reusable transfer buffer avoids allocating a fresh copy buffer for every body chunk.

Each transfer uses its own temporary file. An interrupted, truncated, oversized or failed transfer preserves the previous destination and cleans its own staging file. Existing unrelated `.part` files are not reused. Hash-verified game/library/asset downloads are checked in staging before adoption.

Only HTTP(S) URLs without embedded credentials or fragments are accepted. Redirects are limited; HTTPS downgrades, redirected mutations and cross-origin requests carrying custom headers are refused. Status errors do not echo response text, URLs or request credentials. This shared helper is distinct from the stricter allowlisted authentication transport described in [Token security](TOKEN-SECURITY.md).

The implementation follows the JDK's asynchronous body-subscriber contract: completing a response with an input stream does not by itself bound the later body read. See the [Java 21 BodySubscriber documentation](https://docs.oracle.com/en/java/javase/21/docs/api/java.net.http/java/net/http/HttpResponse.BodySubscriber.html).

## Integrity and file operations

- Cached client JARs, asset indexes with official hashes, and asset objects are verified instead of accepted merely because they exist. Corrupt files are repaired through staged downloads. Version metadata with an upstream SHA-1 is also checked; older locally reformatted metadata may be fetched once again.
- Library verification adopts replacements only after the expected hash/size checks. Invalid relative library paths and unsafe version-directory segments are rejected, including portable Windows reserved names.
- Imported feature filenames are restricted to portable JAR basenames. Feature enable/disable uses the existing pack transaction, dependency checks, symlink guards and conflict checks. Conflicting files are preserved.
- Centuria archive restore validates loader/version and feature metadata, reconstructs the actual installed-mod inventory and resets launcher-import identity. Fabric, Forge, NeoForge, Quilt and Vanilla restore without silently converting their loader.
- Archive covers and installed-mod metadata have extracted-byte limits. Private backup enumeration streams paths instead of retaining the complete walk in memory. Existing worlds, source files and private backups are preserved.

Official SHA-1 fields are used for compatibility with upstream manifests; this does not authenticate arbitrary metadata supplied by a hostile same-user process. A signed Minecraft/mod distribution trust system is not introduced by this review.

## Resource bounds and maintenance

Asset preparation deduplicates object hashes and submits at most eight worker futures, rather than one future per asset. Session receipts avoid repeated file hashing only when the platform supplies a trustworthy identity/change stamp. A new process verifies files again. Platforms without a trustworthy stamp fall back to hashing.

The preview-image cache holds at most 16 entries. Decoding uses two low-priority workers and a 16-job queue; overload returns a fallback and failed results have a short retry backoff. Installed-mod metadata uses a 1,024-entry LRU cache. Replaced mod-list scans are cancelled, and each row reuses its metadata result. These limits bound retained cache entries and queued jobs, not the entire JVM heap or every live UI reference.

JavaFX is updated from 21.0.2 to 21.0.13.1 across compile, runtime and test dependency locks. Matching OpenJFX Java/native source and notices accompany redistribution, with the source commit and archive checksum pinned. The maintenance series contains upstream security/stability fixes; see [OpenJFX 21 release notes](https://gluonhq.com/products/javafx/openjfx-21-release-notes/) and [JavaFX maintenance releases](https://gluonhq.com/products/javafx/). No Oracle OTN binary is redistributed.

Startup and packaging scripts no longer require a hardcoded `launcher-1.0.0.jar`. Packaged version defaults follow the Gradle project version. Windows push builds skip unrelated documentation-only changes and superseded push builds can be cancelled; shared release builds still require both platforms. Theme startup fixtures now include the theme-settings migration marker so explicit light/dark choices survive settings loading. Release notes are selected for the requested release version.

## Validation

| Local check | Result |
| --- | --- |
| New HTTP safety checks | 26 passed: size limits, redirect/header policy, truncation, timeout, interruption, concurrency and staging cleanup |
| New asset/client checks | 25 passed: corrupt cache repair, staged checksum failures, path validation, smaller artwork limits and warm receipts |
| New archive/metadata checks | 27 passed: invalid imports, five loader identities, cover limits, metadata-cache bounds and original-file preservation |
| New UI/resource checks | 20 passed: normal offline feature moves, conflict/symlink rejection, operation-lock cleanup, bounded preview scheduling and failure backoff |
| Existing startup cache and pack-data checks | 39 cache/native checks and 29 backup/install/undo checks passed |
| Account and skin regressions | 49 token/log checks, 39 synthetic auth checks, 131 auth regressions, isolated Linux Secret Service checks, 35 skin-service checks, 23 wire checks, 16 warmup checks and 14 privacy checks passed |
| Loader and import regressions | 16 command, 71 mrpack, 38 multi-launcher, 4 Vanilla and 34 Modrinth checks passed |
| Input, preset and UI regressions | Existing zoom/menu-movement, 38 preset, 12 motion and 7 mod-toggle flow checks passed |
| Local packaging | Linux image built and content checked; bundled-runtime launcher startup, icons and rendered light/dark frames checked using an isolated profile |

The original HTTP implementation fails the new oversized-image test; the original asset implementation fails the corrupt-cache repair test. The current implementations pass both. This confirms that the new checks exercise the changed behavior.

One local synthetic sample with 1,500 existing small asset files measured **182.231 ms** for first verification and **38.907 ms** for unchanged warm receipts, with **zero additional hashes** on the second pass. This is a single uncontrolled component sample. First verification performs extra integrity work compared with the old existence-only shortcut. It does not establish a launch-speed percentage, an OS comparison or a gameplay performance gain.

An OSV query returned no advisories for the 14 Maven coordinates in the locked launcher runtime classpath, including updated JavaFX artifacts. This lookup does not cover every bundled native component, build plugin or unpublished vulnerability; it is not proof of safety.

## Limits and publication

Windows native execution of this revision still requires the Windows CI runner. Both platform jobs and uploaded asset digests must pass before a shared release is published. The existing 1.0.0 downloads are not changed merely by updating source.

Same-user processes and installed mods remain able to inspect game memory/process arguments. JVM string copies cannot reliably be erased. Real account sign-in, external anti-cheat behavior, every GPU/Linux distribution and every loader/mod combination were not exercised. See [Token security](TOKEN-SECURITY.md) and [platform requirements](LINUX.md).
