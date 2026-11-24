# Planeswalker Ledger and Alignment

- **Date:** November 15, 2026
- **Branch:** `feature/planeswalker-foundation` ([draft PR #61](https://github.com/bradleybogdan-rgb/Realmforge/pull/61))
- **Target:** Minecraft 1.21.1, NeoForge 21.1.248, Java 21

## Intent / requested behavior

Integrate the Planeswalker page, progression tree, and playable Alignment puzzle into the existing Web Ledger, with original artwork, animated controls, and server-owned progression.

## Before and after

The Farstrider preview used the unified wheel and chat commands. The Ledger now opens **Pacts → Callings → Planeswalker**, with an illustrated astrolabe, five browsable Ascendancy paths, active player readings, and an interactive Alignment dial. Players can also open it with `/ascendancy planeswalker codex` in singleplayer with WebGUI.

The real progression path is **Begin Farstrider trial → solve and seal a live lodestone Alignment → unlock Rift Step in the Atlas → equip it in the unified wheel**. The practice dial follows the same rotation rules and stays in the browser. The catalog exposes the authored descriptions for all five paths, with availability labels for gameplay still in development.

## Files and systems touched

- `LedgerWebBridge.java` serves the authored catalog through the existing authenticated localhost Ledger and dispatches typed Planeswalker actions on the game thread.
- `PlanarAlignment.java` provides live ring state with per-session IDs and revisions. The server resolves each turn and seal and checks the player, dimension, visible site, distance, remaining moves, and session validity.
- `Planeswalker.java` records the First Alignment prerequisite before a one-time, server-authorized Rift Step unlock. `ClaimEvents` and `AscendancyCommands` provide the direct Atlas entry point and command fallback.
- `web-ledger/planeswalker-codex.js` and `.css` render the interactive atlas and dial, desktop and narrow layouts, keyboard controls, reduced-motion support, and optional audio feedback. `callings.js`, `ledger.js`, and `index.html` wire the page into Pacts.
- `web-ledger/calling-art/planeswalker.jpg` contains the original astrolabe artwork produced with built-in ImageGen. The prompt requested a tarnished brass astrolabe over a cyan portal in a near-black observatory, framed by shards of the Overworld, Nether, and End, with low luminance, etched details, and no typography.
- `PlaneswalkerGameTests.java` exercises the real server action path, including replay handling, failed prerequisites, and the persisted one-time unlock.

## Save and network compatibility

First Alignment is stored as `planeswalker_first_alignment` in the existing Ascendancy achievements list. Rift Step stays in the existing unlocked ability list, so earlier preview characters keep their unlock. New trial characters earn it through Alignment. Session IDs and revisions belong to temporary server state. The existing wheel snapshot is sent immediately after an unlock. The Ledger catalog is design data, and the action API grants only the implemented Farstrider trial progression.

## Tests and results

- Gradle assembled the preview and completed all configured audits, including the 5/25/75/450 catalog inventory and all 64 Alignment states.
- All four Planeswalker NeoForge GameTests passed in an isolated test world. The full 20-test suite reported three failures in existing Dragonborn tests, already reproduced on unchanged main.
- Local Chromium rendered the actual Ledger assets using a test bridge. Browser checks navigated all 25 skill paths and 75 modifier branches and exercised practice, click-to-turn, live request rotation, sealing, unlocking, and desktop and narrow layouts. Dedicated server tests exercised the live gameplay handlers separately. Embedded WebGUI visual verification inside the Minecraft client remains open.

## Artifact provenance

Built with the repository Gradle configuration and cached NeoForge 21.1.248 development artifacts. The Ledger preview JAR is stored locally with SHA-256 `42fb72e1ab05d91fc0fe03c18382067b3ba6749ecffafecd7e5a062dabbe3b4b`. The draft PR records the source revisions.

## Rollback / removal

Revert the Ledger milestone commit to restore the command-only trial. Existing saves keep their Rift Step unlock through the unchanged shared ability list. New characters already enrolled in the newer trial should complete Alignment and unlock Rift Step before rolling back the Ledger changes.
