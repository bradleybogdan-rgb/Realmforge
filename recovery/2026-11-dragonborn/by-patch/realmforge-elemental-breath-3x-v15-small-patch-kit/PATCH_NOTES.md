# Realmforge V15 – Elemental Breath & 3× Scale

Built on the exact V14 128-block target detection JAR.

- Client visuals: new water/spray/splash and poison-wisp/cloud/mist atlas sprites.
- Forest water uses pre-existing `Kind.POISON`; sea gas uses `Kind.STORM`.
- Combat damage/status is **not** remapped. Forest's gameplay remains poison, and
  sea's gameplay remains storm. Only their particle art and dynamics are changed.
- Particle placement is sourced near dragon mouth, flowing at 1.7–3.9 blocks/tick.
- Impact visuals appear when the visual front approaches a collision.
- Travel-delay damage gates previously used by fire now cover both other kinds.
- Optional LambDynamicLights anchors updated for water/gas with lower luminance.
- Model render scale, stage/registered AABBs, shadow, and step height change
  consistently from 2x to 3x original dimensions.
- V14 dragon hunt detection of 8 chunks remains unchanged.

Validation: headless unit tests plus compiled class and ZIP inspections only.
