# Security policy

Report a suspected security issue privately to **erimu5460@gmail.com**. Include the Centuria version/commit, operating system, affected component, expected impact and minimal reproduction steps. Use synthetic accounts and harmless sample files where possible. Do not send access/refresh tokens, passwords, session databases, complete private logs or worlds.

Please avoid a public issue containing an exploitable vulnerability or personal data before a fix is available. Ordinary bugs can use the [bug report form](https://github.com/ErMuuuu/centuria-client/issues/new?template=bug-report.yml). This is a small independent project; there is no guaranteed response time or bounty program.

## Update scope

Security fixes target the latest development source and the latest published release. Older builds may not receive backports. A source change is not present in an already downloaded application: check the release version and restart Centuria/the game after updating. Windows, Linux and NixOS packages must pass the shared release workflow before publication.

## Trust boundaries

Use a legitimate Java Edition account, review installed mods and download Centuria from this repository's releases. Account sessions use Windows DPAPI or Linux Secret Service without a plaintext fallback. Installed mods and other processes running as the same OS user may inspect game memory/process arguments. No launcher can remove that trust boundary merely by encrypting stored credentials.

The project remains in development. Local checks do not certify every loader/version/mod combination, account, GPU or Linux distribution. No independent penetration test or security guarantee is claimed. See the [token review](docs/TOKEN-SECURITY.md), [latest security/resource review](docs/SECURITY-OPTIMIZATION-2026-12-14.md) and [privacy notice](PRIVACY.md).
