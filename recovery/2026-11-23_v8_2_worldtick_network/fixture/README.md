# v8.2 patcher synthetic ABI fixture

Run `bash recovery/2026-11-23_v8_2_worldtick_network/fixture/verify.sh` using Java/Javac 21. This offline fixture compiles the archived patcher against a synthetic target class built against the legacy single-payload stub, then verifies that the patched class invokes the varargs stub with an empty extras array. It also checks that zero and duplicate patch sites are rejected.

The patcher's ASM BasicVerifier runs against every method of the synthetic patched class. JDK-internal ASM exports are passed explicitly. **This is not a test of the user's JAR, actual NeoForge class linkage, a Gradle build, or Minecraft world creation.**
