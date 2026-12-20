# Automatic game memory

Automatic RAM uses about 25% of total physical memory reported by the operating system, rounded to the closest 512 MiB slider step. It uses total RAM rather than current free RAM or the launcher's Java heap. The previous fixed 4 GiB ceiling is removed.

| Detected capacity | Recommended maximum game heap |
| --- | --- |
| 8 GiB | 2 GiB |
| 16 GiB | 4 GiB |
| 24 GiB | 6 GiB |
| 32 GiB | 8 GiB |
| 64 GiB | 16 GiB |

The initial heap stays at 1 GiB; the maximum is a ceiling the game may grow into, not memory preallocated immediately. On machines with at least 3 GiB, the recommendation leaves at least 2 GiB outside the heap. The existing 1 GiB minimum applies to very small/unknown-memory systems; these are not newly certified hardware targets. OS-reserved memory and rounding can affect displayed values.

New installations start in automatic mode. Existing manual configurations, including older files without an automatic-memory flag, remain manual. The recommendation button enables automatic mode. Automatic settings are recomputed on launcher startup and game launch, so adding RAM does not retain the old fixed maximum. Launch-time calculation returns an immutable pair and does not update JavaFX controls from the game-launch worker.

Validation covers multiple capacities, rounding, headroom, hardware upgrades across restart, live launch-time capacity changes, retained manual values and old-file compatibility. Native JavaFX checks exercise the displayed 32 GiB/8 GiB pair, manual editing and returning to automatic mode.
