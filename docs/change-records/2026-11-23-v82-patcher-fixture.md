# v8.2 packet-send patcher fixture — 2026-11-23

**Status:** Audited offline fixture only; no binary patch or production source integration.

## Intent and files

Add a reproducible regression fixture for the archived `FixV82MapIdentitySend.java` patcher. New files are `fixture/verify.sh` and `fixture/README.md`; the patcher is unchanged. No `src/main`, Gradle, registry, runtime handler, world-save or production packet files changed.

## Compatibility

No save data or network protocol changed. The synthetic fixture uses JDK 21 internal ASM modules with explicit `--add-exports` flags.

## Validation

Passed on OpenJDK 21.0.12.1 in the local container: ASM BasicVerifier (2 synthetic target methods); runtime invocation of the patched descriptor with an empty extra-payload array; negative checks rejecting zero and duplicate patch sites. This validates the patcher against synthetic bytecode only, not the actual JAR, production class linkage, NeoForge build, or Minecraft world creation.

## Provenance and rollback

The original patcher and v8.2 recovery record remain in `recovery/2026-11-23_v8_2_worldtick_network/` on main. Revert this fixture-only directory addition; no binary or save migration.
