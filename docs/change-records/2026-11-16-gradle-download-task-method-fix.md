# 2026-11-16 — Gradle dependency downloader task method dispatch

Observed on Windows PowerShell 5.1 with Gradle 9.2.1: `fetchPinnedCompileDependencies` fails at `build.gradle:182` with `Could not find method downloadVerified() ... on task ... of type FetchRealmforgeCompileDependencies`.

Root cause: The native Gradle task's Groovy `archives.each` closure tries dynamic task method lookup, but `downloadVerified` was declared `private` and is not visible through the decorated task method dispatcher.

Fix: Give `downloadVerified` normal Groovy/public visibility and qualify `this.downloadVerified(...)` inside the closure to resolve the task instance method. No change to the pinned JAR file paths, expected checksums, build task wiring, or game code.

Verification: Source-level inspection of the failing line and method declaration; a full Gradle/NeoForge compile is not available through this GitHub-connected environment. After pulling the new commit, run `./gradlew.bat build --no-configuration-cache`. Keep PR #62 in draft until build and gameplay audits pass.
