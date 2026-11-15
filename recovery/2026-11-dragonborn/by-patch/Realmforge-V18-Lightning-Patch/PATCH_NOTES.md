# Realmforge Dragon Lightning V18

Only the lightning rendering classes changed from V17: `DragonBreathLightningV16`, its `Bolt` inner class and new `TrunkSpark` fallback class. This avoids changing gameplay or any dragon visuals other than sea lightning. The fallback is emitted at once along the full strike; it is NOT a traveling particle stream.

Validation: headless synthetic ParticleEngine test verifies a whole-length strike, persistent reusable mesh, double-sided fullbright connected geometry, and retained impact visuals. Not an in-game shader test.
