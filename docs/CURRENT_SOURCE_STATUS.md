# Current source status — November 3, 2026 preview

The original development note is reproduced below without changing its claims. It describes the source snapshot and is not a new build-verification result.

---

# Banner Claims territory and fortifications preview

This cumulative source preview includes the economy foundation changes.

- Political influence is a circle measured from the holding center. Base radius is 128 blocks, Administrative Offices give 256 blocks, and Civic Administration II/III gives 512/768 blocks. The existing minimum physical founding separation still applies.
- A new holding cannot claim foreign influence. Expansion tests only newly acquired land for foreign influence. Overlaps do not invalidate existing claims. Owner, kingdom member, formal ally, and operator exceptions apply to wilderness block placement and breaking.
- Village allegiance uses the nearest eligible holding whose influence reaches the village. NPC political relations also recognize overlapping influence as border friction. A ready army with a concrete objective can bypass the ordinary relationship threshold, subject to the existing treaty, economic, and campaign readiness gates.
- Defensive Works I/II/III permit up to 6×6/9×9/12×12. Player leaders can purchase expansion from the native infrastructure screen. NPCs weigh the defensive and military value before expanding. Operator resize commands remain administrative overrides. Older footprints are preserved.
- NPCs no longer initiate covert trade sabotage. Existing timed disruptions can expire normally. Expansion forecasts no longer count income from empty holdings.

Standalone strategy and infrastructure audits, Java syntax parsing of changed files, Ledger JavaScript syntax, and 48 source integration checks passed. The older player holding source audit reports its existing garrison-tier assertion failure on the original and updated sources. The full NeoForge build and the 500-cycle world simulation remain unverified because the Gradle wrapper cannot fetch its distribution in this environment.

Further work includes the full personality and warfare overhaul, UI parity, and in-world compatibility and balance checks.
