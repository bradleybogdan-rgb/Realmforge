REALMFORGE V18 — SEA DRAGON LIGHTNING VISIBILITY
================================================

This patch requires the exact Realmforge V17 JAR:
realmforge-1.6.2-dragonborn.18-sea-lightning-dragon-audio-v17.jar

1. Extract this ZIP.
2. Copy the exact V17 JAR into the extracted folder.
3. Run APPLY_PATCH.bat. It creates realmforge-1.6.2-dragonborn.18-sea-lightning-visibility-v18.jar.
4. Remove the older Realmforge JAR from your mods folder. Install only V18.

V18 changes ONLY the sea-dragon lightning renderer:
- Eliminates transparent sprite gaps between short connected core-mesh segments.
- Preserves the real full-length lightning mesh, channel ramp and ground electricity.
- Adds a bright full-length fallback using the standard Minecraft billboard renderer,
  spawned simultaneously along the entire mouth-to-target path on each channel tick.
  This is a visual safety fallback, NOT a traveling projectile, attack or damage change.
- All V17 dragon sizes, sounds, physics, AI, effects and combat are unchanged.

Testing: headless geometry/coverage tests passed. Minecraft shader and NeoForge
runtime rendering have NOT been tested here. Back up before testing.

V17 input SHA256: 002447C024C964BA955F1B85C6A963523F709FE8FED3B16533AA4CAF500F916D
