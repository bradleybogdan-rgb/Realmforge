# Realmforge Dragon Fire — V10 Two-Form Update

Base: `realmforge-1.6.2-dragonborn.18-v5-particles-2x-dynamic-light-v9.jar`

- Retains exact V9 gameplay classes and existing V5 rounded-fire textures.
- Adds 7 real alpha PNGs to the registered `dragon_breath_plume` atlas.
- Modifies only `DragonBreathEffects$Plume` bytecode to select the correct sprites,
  rotate airborne firebolt sprites toward camera-projected velocity, and change
  a minority of aging jets into transition flames.
- New visual behavior is client-side, preserving fire damage/impact timing,
  dragon collision, and V9 dynamic-light hooks unchanged.
- Uses vanilla/NeoForge `TextureSheetParticle` rendering, **not** the Photon2 API.

## Validation
- ASM structural verification passed.
- Headless palette/selection, atlas-index, rotation and ground-preservation tests passed.
- ZIP archive integrity, entry-level diff and SHA256 verification passed.
- **No actual NeoForge runtime or Photon2 renderer was executed.**
