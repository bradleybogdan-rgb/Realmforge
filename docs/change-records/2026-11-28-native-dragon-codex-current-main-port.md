# 2026-11-28 — current-main native Dragonborn Codex port

**Status:** Draft source recovery, read-only client presentation. Full NeoForge compilation, packet registration runtime, client GUI and multiplayer remain unverified.
**Baseline:** main `43372f93af8ae8a771da5d0c5d47defe6c91d65e`.
**Provenance:** Bounded native Codex implementation and packet contract from preserved draft PR #119, head `a7078fbfbfac577f5d794d3eee19d45d77717f2e`. This port excludes the stacked target-policy wiring and wing-contract changes outside the Codex scope.

## Change

- Add `DragonCodexNetwork`: server-authoritative read-only snapshot, request rate limit, primary-class/alive/spectator checks, bounded text/arrays/prophecy and defensive array copies.
- Add `DragonCodexScreen`: native read-only chapter/plate presentation; selection and refresh only.
- Register request/snapshot payloads and raise the Ascendancy payload protocol version from 11 to 12.
- Fall back to the native Codex when the Ledger web page is unavailable, both at the established desk interaction and `/ascendancy codex`.

## Compatibility and safety

No persistent player/world data keys, registries or entities are added. Network protocol changes to 12; clients and servers must use compatible builds. The request contains no player-selected progression values and cannot mutate research. The server constructs snapshots from `Dragonborn.view`, rejects non-Dragonborn/dead/spectator callers, and throttles repeated requests. Compatibility with protocol 11 is not asserted.

## Validation

- **Fresh source-contract audit: 33/33 checks passed** against exact fetched branch source, covering packet direction/registration, authorization, request rate limiting, bounded snapshot values, defensive copies, protocol 12 registration, native-screen wiring, desk/command fallbacks and read-only scope. This independent audit is not a production Java/NeoForge compilation.
- **Previously executed extracted Snapshot/codec simulation on the preserved PR #119 source:** 150,400 assertions passed (5,000 Unicode round-trips, 5,000 raw UTF-16 cases and bounded/defensive-copy checks). The network and screen files in this port are byte-for-byte identical to those tested on PR #119.
- Full NeoForge/Gradle build, actual payload codec/registration, classloading, GUI rendering, multiplayer and in-world tests remain pending. Hosted Actions failed before runner assignment (`steps:null`), not as a confirmed compilation verdict. The committed Python audit scripts have not been run in this environment.

## Rollback

Revert this PR: remove `DragonCodexNetwork.java` and `DragonCodexScreen.java`, restore protocol version 11 and the prior command/desk fallback, and remove the two Codex audit scripts, workflow and change record. No save migration or data deletion is needed. Keep PR #119 and its historical branch intact.


## Hosted validation attempt

PR #134 triggered runs **46149685599**, **46149685580**, **46149685607** and **46149685561**. All completed as failures before runner assignment; each job response had `steps:null` and `logs_url:null`. No retries were initiated. This is not a Java/NeoForge compile verdict.