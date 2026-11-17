# Restore authored Riverstone NPC hold baselines

User's Nov 17 screenshot confirmed old concentric-wall architecture after Quickstart/tier upgrades. Root cause: source recovery commit e08e8b39834a63d482a27780e9e3350508a38dc9 removed the four authored Riverstone NBTs and restored culture-specific keep72 selection. PR #65 varied those old templates.

Restore exact four binary blobs from historical commit 216a60f677d6bc57da60c686cb0a7afb5118e786. Verified all four Git blob hashes against the user's original FIXED patch ZIP. No alteration of original authored assets. New cultural aliases reference shared original authored geometry, use culture-specific stone/wood palettes with property transfer, and retain deterministic procedural crests/trim/orientation. All eight cultures select the restored L1–L4 family. Quickstart pins the same desired IDs as construction and upgrades. Old keep72 and proc1 identities remain resolvable for exact restoration before migration. Player holding templates are unchanged.

The authored dimensions are 41x24x41, 129x56x129, 149x96x149 and 209x104x209. The basement of L3 is offset 24 blocks below ground; L4 remains surface-only. Existing economy and siege claim sizes are unchanged. Actual structures can extend beyond the current economic claim; new construction and replacement are blocked on overlap with another registered claim or the world border. This does not expand protection over unclaimed spillover, prevent future wilderness construction, or guarantee that unclaimed player builds without block entities won't be overwritten. Do not use on a valued save until protection and performance are tested. Existing hold migration waits for loaded footprints and the old restoration snapshot; no forced loading. Large dense designs can cause tick stalls and memory pressure.

Validation: exact resource hashes checked against archived patch; source mapping audit expanded for all 32 culture/tier combinations. Full Gradle compilation, Minecraft startup, actual Quickstart rebuild, placement performance, cultural block-state compatibility and siege routes remain to be tested. Use a backup/disposable world. Reverting after procedural IDs have been persisted requires the corresponding world backup or preserving the new alias loader and asset bytes.

## Compile correction

User's November 17 Gradle log showed one Java compiler error: local variable `depth` in `NpcHoldTower.build` conflicted with the pre-existing support-depth loop. Renamed the vertical-offset local to `basementDepth`; no behavioral changes. Full rebuild pending.
