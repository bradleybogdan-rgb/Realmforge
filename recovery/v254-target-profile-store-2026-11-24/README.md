# v25.4 target-profile store — standalone source recovery

This recovery adds only the dependency-free Java serialization model for client-local target profiles. It does not add a menu, packet, registry, entity behavior, world SavedData or callsite.

- Source provenance: PR #50's stacked draft, blob `7d6082b0ccd015adc4b2d318255e58dcb374d7ea`.
- Audit provenance: PR #50's stacked draft, blob `1f2e2e2324ecd9f4c86054f995d5bed1124aaab3`.
- Branch #50 depends on the unmerged server-policy PR #49; this isolated extraction is based on main instead.
- Small improvement over the recovered draft: name truncation counts Unicode code points to avoid cutting a surrogate pair.

Run `recovery/v254-target-profile-store-2026-11-24/verify.sh` from any working directory. Requires Java 21.

This remains a standalone serialization foundation. Its API and config-file use are not yet connected to the client UI. Rollback: remove the two Java files, this recovery script and change record. No world-save or network rollback is required.
