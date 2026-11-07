# Realmforge · Phase 1 experiment — Conquest outcomes

**Branch:** `development/realmforge-conquest-outcomes-phase1`
**Stable gameplay parent:** K3 source, promoted to `main` as commit `af1232248e364c735b31fd3f3e87a1e25685ac11`
**Status:** experimental, not an approved baseline. Phase 2 (vassals, final-capital sieges) is deliberately **not implemented**.

## Why

Every early-game conquest is geographically isolated. Automatically annexing every occupied holding is therefore a poor proxy for tactical intelligence. Three purposeful decisions now exist: **annex, sack, raze**. Liberation was removed from this phase because present-day diplomacy does not yet make it a compelling strategic action; a future coalition/defensive-pact overhaul can revisit it.

**Success criteria** are action correctness and strategic agency, **not identical growth, conquest quotas or uniformly prosperous kingdoms**. Actual bankruptcies, risky annexations and kingdom failures remain legitimate outcomes.

## Initial mechanics (subject to live Minecraft verification)

| Outcome | Real transaction | Expected strategic purpose |
| --- | --- | --- |
| Annex | Existing claim transfer, real surviving roster occupation, real upkeep, continue campaign | Expansion when economic value/security justify it |
| Sack | Defender retains ownership; transfer bounded existing treasury emeralds to attacker, degrade one invested building, consume the existing defeated garrison, require holding-wide recovery before any kingdom can sack again | Earn resources or impair production without new holding obligations |
| Raze | Delete only a verified, noncapital NPC claim and kingdom territory, forfeiting its actual infrastructure; leave physical blocks as unclaimed ruins, not forced terrain destruction | Deny a stronger enemy a valuable exposed base, without the costs of holding it |

### Important boundaries

- **This first playable prototype presently resolves NPC vs NPC virtual sieges only.** That is a temporary implementation/testing scope, **not a completed player-parity feature**. Before Phase 1 is accepted, the same authoritative conquest outcome transactions and economic consequences must support player-led victories as well, with intentional player interaction and in-game verification. Last-capital sieges still belong to the later vassal phase.
- A capital remains invulnerable under existing code, even if it is its kingdom's last hold. That is intentional until vassalage can safely preserve its owner.
- The new `ConquestOutcomePolicy` is a dependency-free deterministic ranking model. It uses actual budgets, ownership, military strength, troop positions, and invested infrastructure. Outcomes are not assigned by quotas, probabilistic outcome mixes or arbitrary minimum frequencies.
- Actual cession/deletion must succeed before a holding leaves the defender; if a claim transaction rejects, try the next ranked outcome.
- Defeat does **not** mint the former 30 emeralds for a conquered holding. Sack loot is a verified debit/credit of existing treasuries; no inventory emeralds are touched.
- `lastSackedAt` and `lastSacker` are optional new saved holding fields. For old saves, the default is no prior sack.
- Existing diplomatic gifts and territorial cessions are unchanged. No new dedicated post-conquest gifting system.
- True physical destruction (terrain, player-built Minecraft blocks) is **not** allowed by this economic simulation prototype. A razed former hold remains as unclaimed structure ruins until rebuilt by a separate future mechanic.

## Required evidence and acceptance gates

1. **Build:** Java 21 / NeoForge 1.21.1 Gradle build; all inherited audits plus `auditConquestOutcomePolicy`.
2. **Live scenario:** pinned development commit built by isolated GitHub Actions CI harness; 8 kingdoms; matched starting-state seed; at least one successful siege resolution and clean shutdown.
3. **Outcome telemetry:** `CONQUEST_OUTCOME_EVALUATION`, `CONQUEST_OUTCOME_APPLIED`, `CONQUEST_OUTCOME_FAILED`, option score/reason, defender, real treasury and nearby soldiers, hold identity.
4. **Conservation:** total transferred sack emeralds never exceed the real victim treasury; no duplicate soldier identities; raze deletes only the intended noncapital NPC claim; annex transfers only the intended real claim; neither operation touches player/admin claims.
5. **No loops:** same attacker cannot immediately re-sack the same exposed holding; no repeating empty siege or endlessly retrying a failed claim transaction; no destructive option chosen for its own sake.
6. **Integration:** remaining kingdoms continue to use actual existing campaign eligibility, operational peace, economics, garrison administration, and diplomacy. No systemic frozen AI.
7. **Variety:** record actual distribution and decisions; do **not** force all four options to appear if world conditions don't warrant them.
8. **Comparison:** inspect the exact tested source SHA, server logs, event timeline and holding/treasury time-series. Interpreting different winning histories as automatic regression is prohibited.
9. **Long horizon:** follow a successful shorter live run with at least two fresh seeds and longer runs. Only if the majority of circumstances look causally credible should phase 1 be promoted to the next **experimental** phase.
10. **Player parity / user experience:** verify the same annex/sack/raze rules, finances and claim changes apply to player victories; provide a contextual choice with concise consequence previews and server-authoritative validation. Determine the primary interaction and useful secondary surfaces (banner, World Map, Ledger) based on real Minecraft client testing. Pending choices must survive unloading/reconnect and never resolve twice. Review accessibility, visual clarity and navigation length. This criterion cannot be marked complete by NPC-only headless simulations.

## Work sequence

- `development/realmforge-conquest-outcomes-phase1`: production gameplay edits and pure Java audit.
- `testing/realmforge-conquest-outcomes-phase1`: disposable real-server CI and pinned `test_request.json`. CI-only RCON hooks live **only in the runner checkout**, never in production.
- Future phase 2 branch is created **only after evidence acceptance**, branched from the approved phase 1 code and still away from the frozen K3 baseline.
- Never merge an experimental outcome branch into `main` before final approval and regression evidence.

## Known unknowns

- Starting siege target planners never considered choices other than annexation; scoring post-victory may reveal repeated high-risk assaults that are better treated as raids at *war-declaration* time.
- Current income belongs to a kingdom rather than each holding as an independently stored local treasury. Sack uses bounded real treasury withdrawals from the owning kingdom, based on the captured site's income and investment.
- No guaranteed test distribution: a single seed may not produce any strategically valuable razes; use targeted scenario tests rather than tweaking AI to enforce variety.
- Raze leaves physical tower/terrain as inert ruins; client visuals should be checked before accepting the design.
- Player conquest UX, shared authoritative player-NPC conquest transactions and player kingdom economic parity are **not implemented yet**. They are required for Phase 1 feature acceptance, although the current NPC simulation prototype is allowed to validate decision mechanics first. Offline protections and vassal tribute remain out of scope until separately developed.
- UI design review is tracked in [cross-cutting UX issue #16](https://github.com/bradleybogdan-rgb/Realmforge/issues/16). The kingdom influence overlay belongs on **Xaero's World Map**, not the minimap, and is deferred in [issue #15](https://github.com/bradleybogdan-rgb/Realmforge/issues/15). Neither item justifies interrupting the active conquest simulation tests.

## Iteration V5 — user-directed decision design (November 7, 2026)

**Only three conquest resolutions remain: ANNEX, SACK, and RAZE.** Liberation is deferred to a separate future diplomacy overhaul. The exact V5 candidate gameplay SHA is `dba617ff806e03820818164b084c8be999298283`.

- **Annex:** no direct emerald reward. Value sustainable income, actual supporting soldiers, estimated friendly reinforcement arrival versus enemy reaction, viable follow-on offensive targets, projected withdrawal, war weariness and the current operational posture. An isolated first conquest can be a legitimate forward operating base; it should not become a disposable isolated holding when the army is forecast to go home.
- **Sack:** extract bounded existing treasury emeralds from the defeated kingdom (no independent per-holding treasury exists yet). Attribute plunderable wealth to the site's share of actual productive infrastructure income, with premium multipliers from real developed Treasury Offices and Markets. Damage one legitimate piece of infrastructure without invalidating fort footprint. Preserve six-cycle holding-wide raid recovery.
- **Raze:** deny enemy infrastructure, actual income and growth, and real local regiment/company capacity when the invader cannot feasibly hold the position or its destruction is strategically more valuable than loot. No fabricated raze emerald payout. Remove only an exact NPC-owned noncapital claim; do not destroy player-built blocks.
- **Virtual and physical NPC sieges:** both use the same post-victory resolution rather than allowing physical sieges to bypass strategy.
- **No mandated frequency or even distribution:** inspect *reasons and consequences* for decisions; avoid tuning merely to increase sack/raze totals.

Two actual 360-cycle NeoForge 1.21.1 test jobs have been requested on the pinned candidate source: [seed 713317](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42359302628) and [seed 583579](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42359324939). **This note is not a claim that they have passed or that their outcomes were accepted.** Check game-native event logs, finances, post-victory strategic posture, annex longevity, and repeat assaults before approving.

**Still open:** player kingdom equivalence and intuitive three-choice victory UI, old-save compatibility, additional long-horizon/world seeds. Capital sieges and vassalization are deliberately not part of Phase 1.
