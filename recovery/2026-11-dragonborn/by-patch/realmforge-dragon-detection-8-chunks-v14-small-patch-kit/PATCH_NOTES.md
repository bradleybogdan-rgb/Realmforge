# Realmforge V14 — Dragon Target Detection

- Input: `realmforge-1.6.2-dragonborn.18-two-form-breath-v13.jar`
- Output: `realmforge-1.6.2-dragonborn.18-eight-chunk-target-detection-v14.jar`
- File replaced: `com/bannerclaim/ascendancy/dragonborn/DragonWarOrders.class`
- DragonWarOrders `tick`: search `AABB.inflate(72)` -> `AABB.inflate(128)`
- Target search predicate: 72-block squared distance (5184) -> 128-block squared (16384)
- Anchor leash: 126-block squared (15876) -> 128-block squared (16384) at three sites
- Directly ordered target allowance remains 256 blocks (65536 squared)
- No change to attacks, allegiances or dragon size
- Verified with `DragonDetectionV14Test` (headless). Runtime not executed.
