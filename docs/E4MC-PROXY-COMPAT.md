# e4mc proxy compatibility fix — runtime 1.9.1

The runtime 1.9.0 shipped with launcher 1.2.0 could crash Minecraft 26.3 during client initialization when e4mc 6.2.3+modern was installed. e4mc's late MixinExtras `@WrapOperation` handler expected Netty's `Bootstrap.connect(InetAddress, int)`, while Centuria's proxy transformer had rewritten that invoke to `connect(SocketAddress)`. This changed the operation signature before the late injector validated it. It affected startup even with the proxy disabled.

Runtime 1.9.1 routes the endpoint arguments and then calls the original Netty overload. The invocation owner, name, descriptor and result stay intact for third-party injectors. With the proxy off, the original InetAddress object/port or unresolved hostname/port are preserved; no hostname lookup is introduced for the String overload. The game-connection and legacy-pinger adapters both use this fix. No third-party mod is removed to apply it.

## Regression evidence

- The new signature-preservation check fails against runtime 1.9.0 with the same InetAddress/SocketAddress mismatch.
- The fixed runtime passes that check and executes all three transformed connect overloads in the JVM with generated Netty stubs, verifying valid bytecode and unchanged disabled-proxy arguments.
- Existing 643 HUD, 150 settings and 34 proxy protocol/tunnel/denial checks pass.
- An isolated Minecraft 26.3 / Fabric 0.20.1 session with the performance pack's 47 original mod JARs, including e4mc reaches a stable title screen and shuts down normally on Linux/X11. Only the crash-report assistant is excluded from this fixture so failed test launches cannot open desktop report dialogs. User accounts, settings, worlds and private logs are not copied.
- The isolated Minecraft 1.21.1 local SOCKS5 status/pong, separate legacy ping and native login/disconnect regression is used to check the enabled-proxy path after the signature fix.

These checks do not constitute real-account sign-in, an external-server/e4mc relay session or Windows gameplay certification. The public 1.2.0 release archives are not changed by a local/runtime source fix. Restart the launcher before starting the game to load its rebuilt bundled runtime.
