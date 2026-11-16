# 2026-11-16 — Gradle-native compile dependency bootstrap

Windows PowerShell reported `fetchPinnedCompileDependencies FAILED`, exit 9009, because the previous build logic executed `python`, which was not installed or available on PATH. The failure happened *before* Java compilation.

Replaced the Python-based Gradle Exec task with `FetchRealmforgeCompileDependencies`, a Gradle/Java implementation. The source still pins the exact original SHA-256 digests and filenames for Dragon Survival, GeckoLib, and LambDynamicLights, extracting the Mojang-mapped lighting API from the same double-nested archive. Previously verified JARs are reused and corrupt JARs are replaced only after a verified download. Explicitly supplying all three custom compile-JAR paths still skips the fetch.

Use `./gradlew.bat build --no-configuration-cache` with JDK 21. No Python installation is required. Keep PR #62 draft: the change has not yet been compiled in this tool environment, and later Java compiler failures may surface.
