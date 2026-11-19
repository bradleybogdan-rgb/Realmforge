# BF1 — physical battlefield command authority (2026-11-19)

## Intent / requested behavior
Introduce shared battlefield awareness and an independent basic NPC commander per kingdom in an existing physical field battle. Player commands must remain authoritative. Leave virtual rolls, siege capture, the architectural branch, and economy unchanged.

## Before and after
Before: physical companies retained campaign destinations and local native combat. After (JVM opt-in -Drealmforge.battlefieldCommander=true): every 40 ticks the existing physicalization scheduler publishes a transient allocation from live complete roster positions in saved field membership. Each AI kingdom independently assigns hostile targets with distance, own-side current commitments and hysteresis; existing BannerAI consumes the chosen temporary destination on the normal NPC update cadence (100 ticks). No soldier-level attack rewrite, regroup teleport, formation rewrite, or campaign mutation. Operator diagnostics: /bannerclaimpatrol fieldorders shows current assignments. No command to player regiments, artillery, explicit HOLD, withdrawal, reorganization or locally routed regiments. No tactical order for virtual/incomplete rosters or protected siege fronts. Tactical targets use a four-block approach offset and stop advancing within eight blocks. Native combat still decides individual attacks. Allied kingdoms remain separate commanders.

## Files and systems touched
BattlefieldCommandPlan.java pure allocator; PatrolManager.java physical group snapshot and transient order authority; NpcKingdomManager.java movement precedence; ClaimEvents.java read-only active-breach guard; build.gradle and BattlefieldCommandPlanAudit.java standalone check. Existing BannerAI, RegimentCommandBridge, strategic simulation, siege rules, client handlers, Ledger, network and combat casualty ownership are unchanged. Default off until tested.

## Save and network compatibility
No saved fields, registry changes, packets, world writes or new mobs. Campaign coordinates remain authoritative on release. A transient fieldCommandApplied marker preserves local rout only when BF1 actually owned the prior movement. Orders are ephemeral, scoped to server and saved battle ID, refreshed every 40 ticks and age out after 100 ticks. Existing deployment and diplomacy guards remain. No automatic takeover of player units.

## Tests and results
Java 21 compiled the exact pure allocator and audit blobs (72fa82565b498b64e3214e99e618786f1106b215 and 9024b66f0155235026e320dcf9bc4b57ec88a1c0). 26 direct assertions passed: six regiments, opposite approaches, separate sides, spread commitments, deterministic order, stable destination, reinforcements, neutral/player/dead exclusion as applicable, retreat/rout/hold/virtual/artillery/non-AI protections. No NeoForge compile or physical runtime testing yet. Must run full Gradle build and disposable-world NPC v NPC and mixed six-regiment cases with opt-in. Use /bannerclaimpatrol battlezones and /bannerclaimpatrol fieldorders to compare membership and directives. Observe path failures, native target acquisition, order switching, local routing, retreat, siege exclusion, chunk unloads and player controls before enabling by default.

## Artifact provenance
Source base main 179cca93460b302b3c3c75209fa947dcc1fb7e8f. Experimental BF1 only; not based on architecture PR #90. No compiled mod JAR. Standalone Java regression output generated outside Minecraft.

## Rollback / removal
Leave JVM switch unset to disable. Revert BF1 commit if necessary; no migration or saved fields to remove. Do not merge or enable by default until compilation and live gameplay pass.
