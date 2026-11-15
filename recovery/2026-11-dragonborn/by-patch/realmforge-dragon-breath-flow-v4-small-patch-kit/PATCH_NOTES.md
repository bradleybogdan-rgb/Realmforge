# V4 implementation notes

- `DragonBreathFlowV4.emit` is invoked once on the client after sprite/level guards.
  Only FIRE is enhanced. Source is at `developer_source/DragonBreathFlowV4.java`.
- V3 `DragonBreathLayers.emitFlow` no-ops only for FIRE, so its previous pre-staged
  beam does not duplicate the velocity-driven particles. Non-FIRE remains unchanged.
- The original per-cell accents are skipped for FIRE via `emitAccent`, while
  the original `spill` function continues running for ground impact visuals.
- Core, intermediate, and outer lanes use independent smoothly varying count
  schedules and a randomized near-mouth sub-tick offset. The visual target is
  ~63% gold, 23% orange, 14% red by emitted count, not a strict image coverage.
- `Plume` long-speed branch keeps drag near 0.98–0.99 instead of 0.91, so
  particles cover meaningful distance during their own lifetime.
- Six 64x64 textures have a subtle alpha-edge blur; no custom additive RenderSystem
  state was introduced. A separate glow render pass could be considered later.
- Bytecode patch targets exact 1.6.2-dragonborn.18/V2/V3 binaries; do not apply to
  other Realmforge versions. The full project source was not available for this
  exact binary, so only the V4 helper source is included.
- Verified: headless gold/orange/red balance, movement velocities, emission
  near mouth, nonfire isolation, ember fall/fizzle, and ZIP entry hashes.
- Not verified: in-game Minecraft renderer, collision at high speed, shader interaction.
