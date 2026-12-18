# Token security review — 13 December 2026

This review covered local source inspection, synthetic authentication tests and a read-only scan of selected owned files. Real tokens and desktop keyring contents were not read or printed. It is not an independent penetration test or security guarantee.

## Findings and storage

`SecretRedactor` previously missed Xbox `Token`/`RpsTicket`, `id_token`, certain Authorization headers, legacy `--session` arguments and some escaped quoted values. Coverage was extended and tested for fragmented writes, long values and regex stack overflow. This finding does not establish that a real token previously leaked.

Linux credentials use libsecret/Secret Service with launcher/account scoping and no plaintext fallback. `microsoft-accounts.json` contains account metadata, not tokens. The inspected metadata file had mode `0600`; its keyring directory had `0700`. Windows uses current-user DPAPI and an owner-only ACL. That native Windows storage path was reviewed in source but not executed during the Linux security review.

Authentication requests are restricted to allowlisted official HTTPS endpoints and methods, with redirects, invalid-certificate acceptance and cookies disabled. Sign-out deletes local credentials and blocks concurrent sign-in/refresh work from restoring them or launching a new game with the old session. It does not sign out every Microsoft session globally or revoke a token already held by a running game.

## Historical validation

- 49 logging/redaction and 39 synthetic authentication checks passed.
- 40 Linux/keyring checks and 131 synthetic authentication regressions passed, including Linux native-library selection. Native storage ran in an isolated D-Bus session with a temporary GNOME Keyring, not the user's desktop keyring or KWallet.
- 87 selected account-metadata, log and pack-configuration files were scanned without a candidate token finding under the detectors used. This is not a full-disk scan or proof that every secret format is detected; long Java names were excluded using JWT-header validation.
- Old game-argument fixtures were unavailable, so that test section was incomplete. Source inspection confirmed that the game receives a Minecraft access token, not the refresh token.

Local evidence is retained under `verification/security-review/` and is excluded from public source and release assets.

## Trust boundaries

The Minecraft access token is supplied through game process arguments and the child-process redaction environment, and exists in game memory. Same-user processes and installed mods may access it; an OS keyring does not remove this boundary. There is no claim of protection against untrusted mods.

JVM strings cannot reliably be zeroed; clearing byte buffers does not prove every memory copy disappeared. This review did not perform a real Microsoft sign-in or test live service behavior. Restart the launcher and game to activate updated log redaction.

## Follow-up — 14 December 2026

The [security and resource review](SECURITY-OPTIMIZATION-2026-12-14.md) reran the synthetic authentication/redaction and isolated native Linux storage checks. The shared non-auth HTTP helper now bounds complete response bodies, refuses credential-bearing cross-origin redirects and emits sanitized transfer errors. Custom-skin fallback logging no longer includes its source URL/path. These changes do not remove the same-user/mod trust boundary described above.

## Development update — 18 December 2026

Secure storage is now optional for a verified Microsoft session. `SessionTokenStore` uses the existing libsecret/DPAPI store when available, and otherwise retains the authenticated refresh state only in the launcher process. The account screen marks this as session-only and explains that closing the launcher requires signing in again. No plaintext credential file is introduced. Cached state is reverified through the existing official backend before each launch; ownership/profile checks, expiry, client-ID checks and revocation gates are unchanged. A new process cannot use a session-only account's public metadata to launch.

Temporary sessions do not repeatedly retry a failing vault on refresh. Sign-out clears their memory even if the unavailable vault cannot be reached; the separate Forget operation remains strict and reports inaccessible persistent credentials instead of claiming they were erased. Previously stored secrets may require unlocking the OS store to erase. Byte buffers are copied and cleared on replacement/removal; the JVM memory limits in the trust-boundary section still apply.

Validation: 53 synthetic authentication/localization checks passed, covering unavailable stores, mandatory ownership, per-launch refresh, sign-out, strict erasure, changed identity/client ID, new-process login requirements and an in-flight refresh/sign-out race. Real JavaFX checks passed for the EN/TR Account Manager recovery button and the temporary-session badge/explanation. Existing bridge and updater/data-preservation checks passed. No real Microsoft credentials were used in these tests.
