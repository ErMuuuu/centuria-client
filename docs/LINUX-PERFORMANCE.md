# Linux feature audit and historical Windows timing comparison

Recorded on 13 December 2026 on CachyOS/Hyprland. The checked Linux package starts and passed the scoped checks below. This is not proof that all features work in every Linux environment. In particular, **automatic Linux system-theme following is not implemented**: `Theme.detectSystemDark()` defaults to dark outside Windows. Manual light/dark selection works.

## Startup and screen timings

Times are medians in seconds. Native startup used three Windows and five Linux trials; each UI operation used five per platform.

| Operation | Historical Windows | Checked Linux package |
| --- | ---: | ---: |
| Native process → visible main window | 2.579 | 1.769 |
| First mod screen, 70 cards | 1.180 | 0.977 |
| First Features screen | 0.414 | 0.449 |
| First Settings screen | 0.193 | 0.239 |
| First pack details, 100 mods | 0.499 | 0.221 |
| Local Microsoft sign-in dialog | 0.678 | 0.192 |

Linux native series: 1.810 / 1.732 / 1.795 / 1.769 / 1.768 seconds (range 1.732–1.810). Windows: 4.496 / 2.559 / 2.579 (range 2.559–4.496). An earlier Linux series was 2.781 / 2.526 / 2.416 / 2.383 / 3.490, median 2.526.

The window-restoration fix did not change the first-start path. File caches, background load, power/thermal state and compositor timing were uncontrolled; the later Linux improvement cannot be attributed to that fix or converted into an OS-only percentage gain. Some Linux screens were slower, as shown in the table.

## Method and comparison limits

Windows evidence came from the user's 12 December backup and was recorded on 11 December 2026, using the latest post-`privacy-home` native measurements and matched five-trial UI series. Original source paths/harness were retained locally.

Native timing started immediately before process launch and ended at an owned visible window at least 400×200. Both sides polled every 25 ms; Windows used Win32 plus child-process discovery, Linux used X11/XWayland `_NET_WM_PID`. Polling overhead differs. Each trial used an empty isolated profile with Discord disabled and the package's own runtime. A fresh profile is not a cold OS/file-cache boot.

Matched UI conditions were a 1150×850 scene, dark/Turkish configuration, 100 synthetic installed mods, three packs, 100 local-server results/70 rendered cards and `-Xms128m -Xmx512m`. Only the harness's own Hyprland window was floated/resized. Earlier mismatched-size trials were excluded. `ready_ms` includes transitions, the FX queue and layout until the expected node/data exists; it is not physical pixel-presentation latency. `shell_construct_to_show_return` excludes JVM startup and was not substituted for native startup.

Both records reported an Intel Core i5-1235U, 10 cores/12 logical processors. Windows used Java 21.0.11; Linux used packaged Java 21.0.13.1, JavaFX 21.0.2, kernel 7.3.8-1-cachyos and Hyprland 0.57.2 through XWayland. Application revisions also differed, so this was not a simultaneous controlled same-code OS experiment.

The Microsoft row used a synthetic local device code and measures dialog startup only. Real sign-in, download speed and Minecraft startup were not measured. No comparable real-game Windows startup record was found; synthetic library/native preparation was not presented as gameplay startup.

## Historical feature audit

| Scope | Passed checks | Limit |
| --- | --- | --- |
| Version/preset/runtime rules | 86 | Fixtures and source checks |
| Appearance/theme | 6 | Manual selection; Linux system-theme following absent |
| Library merging/resolution | 4 + 9 | Local fixtures |
| Mod install/update/disable/rollback | 70 | Local HTTP/filesystem |
| mrpack imports | 71 | Synthetic safety/transaction cases |
| Skin service/HTTP | 35 + 18 | Synthetic account/server; no live upload |
| Skin Studio | 52 | Real JavaFX preview, synthetic profile/application |
| Feature controls | 63 | State/layout, not every in-game visual effect |
| Discord preferences | 25 | Fake transport; no live presence |
| Window/privacy preferences | 67 | Owned real Hyprland window |
| Linux/native/keyring | 40 plus library selection | Isolated D-Bus/GNOME Keyring; no desktop KWallet |
| Microsoft authentication chain | 131 | Synthetic service, not real OAuth/entitlement |

Separate Linux gameplay checks passed 19 standalone and 20 full-FO zoom cases in Minecraft 26.3; preset installation passed 38 backend/nine UI cases; hover hints passed 15 mouse checks. None establishes all Minecraft versions/effects/hardware combinations.

## Window-restoration fix

Simulated game exit left `Stage.isIconified()` true while `isShowing()` was already true. Relaxing only the visible-state condition did not fix it. Linux restoration now remaps minimized windows with `hide()`/`show()`; other platform paths remain unchanged. With restoration disabled, the window stays minimized. Saved size/preferences were included in the 67 checks.

The checked historical launcher JAR hash was `56fdaf2f3af32a3ee726a6b7cee2adae7aa75dc7d3483a9a2d90536f58e4adcd`; it is not the identity of every later release. Windows `NOSHARE_DELETE` fixtures were adapted to Linux post-commit path conflicts, and settings-write failures used directory permissions rather than Windows locks. Some GTK resize warnings appeared without failing the restoration/size checks.

Raw CSV/JSON, earlier series, environments, fixture results and measurement harnesses remain under ignored `verification/linux-timing/` and `verification/linux-audit/`. They are intentionally not distributed. Re-measure only with an isolated profile/window and new output directory; do not reuse a real account/world. This report keeps historical measurements, not a current cross-platform performance promise.
