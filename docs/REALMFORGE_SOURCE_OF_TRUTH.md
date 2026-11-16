# Realmforge — source of truth and reversible development

GitHub `main` is the shared source for Realmforge and the starting point for every new change, regardless of which app or assistant produced it. “Add it to main”, “update main”, and “add this to the main mod” are requests to land and verify the source-backed change on GitHub.

## Permanent record for every accepted update

1. **One bounded GitHub branch and PR per cohesive update.** Start from current `main` and check for concurrent changes. Write the exact feature request and intended change before editing.
2. **Keep source and assets in Git.** Put runtime Java in `src/main/java`, resources in `src/main/resources`, and audits or tests in `src/audit` or `src/test`. Document recovered code and the input artifact when importing a binary-era patch.
3. **Create a dated change record** in `docs/change-records/YYYY-MM-DD-short-name.md` with intent, before/after, paths, server and client handlers, Ledger/NPC/player interactions, save and packet compatibility, tests, artifact provenance, and how to undo the change. `tools/verify_source_change_record.py` fails a PR that changes gameplay code without a completed record.
4. **Build from a pinned Git commit.** Run `./gradlew --no-configuration-cache --no-daemon clean build` with Java 21/NeoForge 1.21.1, plus focused tests and actual in-game cases when applicable. GitHub Actions publishes a SHA-tagged compiled artifact and hashes for successful builds. CI evidence is not an in-game test.
5. **Only then merge to `main`.** Verify the new `main` commit and, if available, check the source-built artifact. If a significant gate is not met, leave a PR open and report what is incomplete; don't call it merged or playable.
6. **Explicit removal is reversible.** When asked to "take that out", locate the feature's record, commits, assets, data keys, other features that reference it, and tests; then use a targeted revert or removal PR. Do not delete a saved-data key without considering old worlds.
7. **Preserve evidence for unrecoverable binary patches.** Keep original ZIPs and source snippets under `recovery/` plus hashes and references. `recovery/` does not participate in Gradle compilation and must not be presented as source parity with a shipped JAR.

## Boundaries

- A compiled file or a ZIP uploaded to ChatGPT, and an unmerged draft branch, are **not** the same thing as updated `main`.
- Changes need not retain unused old class implementations forever: Git history and recovery archives provide that record. Old saves/registry names still require deliberate migration.
- CI retains build artifacts for 90 days. Archive important running and test JARs in GitHub Releases under tags tied to the corresponding source. Record each file's checksum and whether it was supplied externally or built from the tagged source.
- This workflow adds a CI check but does **not** automatically enable GitHub branch-protection rules; required status checks and disallowing direct pushes need to be configured with repository administrative access.
- The active source baseline is the reconstructed v25.4 Riverstone test build. See [the change record](change-records/2026-11-15-v254-source-baseline.md) for the source import, remaining game verification, and rollback instructions. Recovery snapshots under `recovery/` preserve earlier patch iterations.
