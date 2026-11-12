# Realmforge Ledger — Calling catalog synchronization

**Development status:** fixes the outdated Callings overview in the Dragonborn draft branch, but does **not** replace the missing Lich/Lycanthrope Java gameplay source.

## Confirmed root cause

The Ledger's `web-ledger/callings.js` included hand-authored 3-option legacy builds that were never synchronized with the full Calling systems. The Vampire path has a separate live Sanguine Atlas in `web-ledger/bloodweb-v2.js` and `LedgerWebBridge.ascendancyState`, explaining the observed inconsistency.

The user-provided `realmforge-1.6.2-lich.5.jar` already includes:
- `assets/bannerclaim/lycanthrope/design.json` — 20 authored skills, 5 paths, 3 beast forms, 4 coats;
- `assets/bannerclaim/lich/design.json` — 20 authored skills, 5 paths, 3 phylactery finishes;
- `assets/bannerclaim/web-ledger/moon-ledger.js` and `lich-ledger.js`, plus CSS;
- a newer `ledger.js` routing Lycanthrope and Lich to these specialized views.

The GitHub `main` source, from which the Dragonborn branch was started, lacks those Lich/Lycanthrope classes and newer Web Ledger resources. Thus **a JAR built from the old GitHub source will lose those later UI improvements even if the developer has the newer compiled JAR on disk**.

## Fix included in the Dragonborn draft branch

- Removed the stale Moonrunner/Redmaw/Bone Regent/Soul Scribe/Furnace Lung/Ridgewing preview arrays.
- `LedgerWebBridge.ascendancyState` now includes a `callingCatalog`:
  - Dragonborn comes directly from server-side `DragonbornGraph`, with skill ownership, points and clues.
  - Lycanthrope and Lich load their canonical `design.json` resources from the JAR classpath when available.
  - Missing resources return explicit `missing-source`; the UI does **not** invent or display old details as though live.
- `callings.js` renders authored skills, modulations, tertiary options, Ascendancy paths, lineages/coats/finishes or Codex discoveries. Catalog views are labeled as authored previews unless gameplay state is actually linked.
- `ledger.js` prefers the **full specialized Moon Ledger / Ossuary** when their renderer and server state are available, otherwise uses the read-only catalog viewer.
- Vampire/Sanguine Atlas routing remains unchanged.

## Resource sync required before declaring the full fix complete

The Dragonborn source branch still needs the current Lich and Lycanthrope Java sources and packaged design JSON files. The two canonical JSONs can be extracted unmodified from the supplied `1.6.2-lich.5.jar` and placed at:
- `src/main/resources/assets/bannerclaim/lycanthrope/design.json`
- `src/main/resources/assets/bannerclaim/lich/design.json`

These JSONs do not implement gameplay. Until matching current Java source and specialized scripts arrive, the Ledger will correctly show the authored catalogs as **read-only**; it will not claim the missing implementations exist.

For source provenance, compare the extracted SHA256:
- Lich JSON: `35c31862d96c153576b13c8b723dd5b0aba1e6f145eccb358c1e05bcc600f8a9`
- Lycanthrope JSON: `aa1cd319673598e8713e24ea7f510ce0ec9cc9df34cba3753b7760d254579bd4`

## QA

1. Use exactly **one** intended Realmforge JAR; distinguish older `1.6.2-stabilization.1` source builds from later `lich.5` binary-derived builds.
2. Verify the packaged `assets/bannerclaim/web-ledger/ledger.js` routes `openCalling==='lich'` and `openCalling==='lycanthrope'` to the newer viewers, or has the authored-catalog fallback.
3. Open each Calling in the Ledger. The legacy skill names above must not appear as current builds.
4. Verify Lich shows Ossuary Marshal / Grave Jurist / Tombwright / Mortuary Broker / Hollow Pilgrim, and Lycanthrope shows Packwarden / Dire Hunt / Mountain Warden / Moonshaper / White Stalker when their canonical JSONs are bundled.
5. Verify Dragonborn shows Wyrmheart, Breathcraft, wings and the five **sealed** Wyrms, not the obsolete Furnace Lung / Ridgewing / Scaleguard preview.
6. Ensure Vampire's Sanguine Atlas remains functional, and that no false unlock button appears for unimplemented Lich/Lycanthrope/Dragonborn paths.
7. Test Ledger reopening, state refresh, dedicated/client session behavior, and gameplay state once the matching source is merged.
8. `./gradlew build` and in-game QA remain required; GitHub Actions runners are currently failing before job steps and do not constitute passing verification.

**No change to world generation, structures, saved claims or multiplayer world content.**
