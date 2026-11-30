# 2026-11-25 — Native Dragonborn Codex registrar-separation audit

**Status:** Test-only recovery enhancement on draft PR #119; not merged.
**Baseline branch:** `recovery/native-dragon-codex-main-rebased-2026-11-25`.
**Scope:** Audit the Codex branch's existing Dragonborn payload registration so the six companion payloads are registered through the shared `ProgressSync` registrar, and are not duplicated in `ClaimMapNetwork`.

## Finding

Current `main` already registers the six `DragonPackets` payloads from `ProgressSync.register`, which is on protocol version 11. PR #119 changes that registrar to version 12 and adds `DragonCodexNetwork.register`. The recovery branch retains the existing six-payload registration in `ProgressSync`; it does **not** add a second `DragonPackets.register` call to `ClaimMapNetwork`.

The separate draft PR #108 proposed adding `DragonPackets.register` to `ClaimMapNetwork`. That duplicates the same payload identifiers in a second play registrar. NeoForge 21.1.1's `NetworkRegistry` documentation describes `PAYLOAD_REGISTRATIONS` as a map keyed by `ConnectionProtocol` and `ResourceLocation`, with a TODO to change the key to a combination of protocol and flow. Duplicate registration therefore warrants a regression guard rather than treating the two registrars as independent.

## Change

- Extend `tools/audit_native_dragon_codex.py` from 40 to 42 source-contract predicates.
- Read the current `ClaimMapNetwork.java` from the PR branch.
- Assert `DragonPackets.register(registrar)` is present in `ProgressSync`.
- Assert that `ClaimMapNetwork` does not duplicate the same registration.
- Retain the existing Codex registration and protocol-12 predicates.

## Validation

- PASS: exact fetched PR-branch sources contain the required registration in `ProgressSync`, and no duplicate registration in `ClaimMapNetwork`.
- PASS: the updated audit contains both predicates and its self-test expects 42 predicates.
- PASS: exact-source contract checks were performed against fetched GitHub content in the connected-source harness.
- NOT VERIFIED: committed audit execution from a full checkout, Java/Gradle/NeoForge build, dedicated-server negotiation or multiplayer/in-world Codex behavior. Hosted Actions has failed before recorded steps; no compile verdict.

## Compatibility

Audit/documentation only. No production source, NBT, SavedData, save migration, packet ID, protocol, registry or gameplay changes.

## Rollback

Revert the audit update and remove this record. No save or network cleanup is required.
