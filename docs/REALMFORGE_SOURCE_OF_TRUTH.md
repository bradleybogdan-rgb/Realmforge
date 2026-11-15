# Realmforge — source of truth and reversible development

**Accepted development instruction, November 15, 2026:** When the owner asks to "add this to the main mod", that means implement the change in the Realmforge source project, commit source/assets/tests to GitHub, verify it builds and works, and merge that source-backed change into `main`. Delivering a modified JAR by itself is **not** completion. If a test JAR is built before the source can be integrated, label it experimental and ensure the source changes remain saved separately with a precise recovery record.

## Permanent record for every accepted update

1. **One bounded GitHub branch and PR per cohesive update.** Start from current `main` and check for concurrent changes. Write the exact feature request and intended change before editing.
2. **Keep authored source and assets in Git.** Primary code in `src/main/java`; tests in `src/audit`/`src/test`; resources in `src/main/resources`. Never substitute `.class` files in `src/main` for an explainable Java change.
3. **Create a dated change record** in `docs/change-records/YYYY-MM-DD-short-name.md` with intent, before/after, paths, server and client handlers, Ledger/NPC/player interactions, save and packet compatibility, tests, artifact provenance, and how to undo the change. `tools/verify_source_change_record.py` fails a PR that changes gameplay code without a completed record.
4. **Build from a pinned Git commit.** Run `./gradlew --no-configuration-cache --no-daemon clean build` with Java 21/NeoForge 1.21.1, plus focused tests and actual in-game cases when applicable. GitHub Actions publishes a SHA-tagged compiled artifact and hashes for successful builds. CI evidence is not an in-game test.
5. **Only then merge to `main`.** Verify the new `main` commit and, if available, check the source-built artifact. If a significant gate is not met, leave a PR open and report what is incomplete; don't call it merged or playable.
6. **Explicit removal is reversible.** When asked to "take that out", locate the feature's record, commits, assets, data keys, other features that reference it, and tests; then use a targeted revert or removal PR. Do not delete a saved-data key without considering old worlds.
7. **Preserve evidence for unrecoverable binary patches.** Keep original ZIPs and source snippets under `recovery/` plus hashes and references. `recovery/` does not participate in Gradle compilation and must not be presented as source parity with a shipped JAR.

## Boundaries

- A compiled file or a ZIP uploaded to ChatGPT, and an unmerged draft branch, are **not** the same thing as updated `main`.
- Changes need not retain unused old class implementations forever: Git history and recovery archives provide that record. Old saves/registry names still require deliberate migration.
- The successful CI artifact retention is **90 days**; the permanent record is the Git source commit and checksummed provenance. A source release can be rebuilt if dependencies remain accessible. Consider attaching public release artifacts to durable GitHub Releases after validation.
- This workflow adds a CI check but does **not** automatically enable GitHub branch-protection rules; required status checks and disallowing direct pushes need to be configured with repository administrative access.
- The November 15 v25.4 recovery is **historical archival only**, not proof that the current `main` builds or reproduces v25.4. See `docs/V254_BINARY_SOURCE_RECONCILIATION_2026-11-15.md`.
