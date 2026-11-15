# Realmforge V19 — sea dragon thunder/electrocution

- Adjusted sea dragon beam renderer to draw thin, jagged connected polylines with independent branching arcs.
- Replaced storm ground-glow visual with electric polylines that stay close to the ground.
- Reduced V18 broad fallback spark size and count.
- Replaced storm hazard's repeated ELECTRIC_SPARK particle emission with connected client geometry.
- Registered new `bannerclaim:dragonborn.storm_thunder` and `bannerclaim:dragonborn.ground_electrocute` events, using the uploaded sounds.
- Added per-chunk electrocution cooldown for charged ground patches.
- Kept other dragon breath attack logic and hazards intact.
- Offline tests: geometric continuity, bolt-width bounds, strike endpoint, ground geometry, audio cooldown, non-storm isolation, class structural verifier.
- **Needs in-game testing.**
