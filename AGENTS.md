# Realmforge repository instructions

Use `bradleybogdan-rgb/Realmforge` on GitHub as the shared source and change archive. Start work from current `main`. See [the source and release workflow](docs/REALMFORGE_SOURCE_OF_TRUTH.md).

When the owner says “add it to main” or “update main”, make the requested change in the active source project, add a dated change record, validate the result, publish the commits to GitHub, and verify that the change reached `main`. Use a pull request to record the diff and validation. Preserve earlier commits and use `git revert` for reversals.

Keep historical patch sources and provenance with the repository. Attach important JARs to releases associated with their source commits, record SHA-256 hashes, and report which checks actually ran. The supplied v25.4 test JAR and its source-built counterpart have separate provenance.
