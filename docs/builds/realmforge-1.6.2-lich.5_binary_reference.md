# Realmforge 1.6.2-lich.5 — user-supplied binary reference

**Provided:** November 11, 2026  
**Build filename:** `realmforge-1.6.2-lich.5.jar`  
**Mod display name:** Realmforge  
**Mod ID:** `bannerclaim` (preserved in NeoForge metadata)  
**Metadata version:** `1.6.2-lich.5`  
**File size:** 124,383,551 bytes  
**SHA-256:** `bc7e937feb14e30431c00d4fa159eba7336acc90061320408a86a3b3f941d459`

## Inspection

The user-provided JAR passed the ZIP archive integrity check. It contains 771 compiled Java `.class` files and **no** Java `.java` source files. This confirms that the artifact is a compiled mod, not an editable source distribution. Its contents have **not** been independently tested in Minecraft.

## Source and artifact status

- **Binary upload:** **Not completed.** The supplied JAR is 124.4 MB, over GitHub's 100 MB per-file Git object limit. No playable JAR has been attached to this repository.
- **Source import:** **Not completed.** The corresponding working Java/Gradle source tree was not provided, and Java bytecode is not a reliable replacement for the original source.
- **Current main source:** still identifies `mod_version=1.6.2-stabilization.1` in `gradle.properties`; it must **not** be represented as a reproducible build of `1.6.2-lich.5`.
- **Verification:** JAR archive structure and metadata only. No clean Gradle build, CI tests, or in-game verification of this exact binary has been performed.

## Completing the promotion

Provide the matching source project (for example the full Gradle project ZIP), import and review the code and assets into `main`, run the repository's build and audit gates, and verify the resulting artifact against the supplied build. Publish the playable binary as a GitHub Release asset or another supported binary distribution, **not** a normal Git object. Keep existing history and known working sources intact during migration.

This document records an externally supplied build **without** claiming that the GitHub source is synchronized to it.
