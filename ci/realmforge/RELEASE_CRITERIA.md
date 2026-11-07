# Realmforge simulation test director — release and gameplay acceptance

**Goal:** a believable, affordable Minecraft grand-strategy world in which the player's actions matter. No requirement for every NPC kingdom to win or expand forever. Real failures and decline are legitimate outcomes; unexplained action loops, permanently idle viable armies, and fake progress are not.

## Test selection (cost-aware)

1. Reproduce a known fault with the shortest real-world horizon or a controlled fixture. Pin exact gameplay source SHA. Never call mock economic outcomes proof of Minecraft behavior.
2. Define a specific production log or decision trigger, the evidence to capture, and a fail/continue rule **before** launch. Check every ~5–20 cycles, depending on expected onset.
3. Stop via the game's native fast-forward cancellation as soon as proof of the failure is obtained; finalize and preserve events, full kingdom state, game performance and exact source identity.
4. If a time budget expires before completion, mark the run **INCOMPLETE**, but save the partial trace and report. Never present it as a full 1,000-cycle pass.
5. Modify the narrowest source mechanism, audit for unintended changes, run a small true NeoForge regression, and then run the next updated build.
6. Only after targeted failures appear solved, perform unchanged-code, independent-seed long-horizon verification. Do not call repetitions iterative development.

## What counts as a meaningful in-world consequence

- Holdings built, lost, captured, occupied or fortified; resource production and field power respond to their real costs.
- Regiments move, fight, retreat, replenish or disappear through accountable real rosters and costs.
- Diplomacy and economy alter available strategic options, cross-border behavior, alliances, budgets or player actions (not just hidden modifiers).
- Kingdom decisions produce readable signals through the map, ledger, claim UI, village speech, events or encounters **when appropriate**. A headless server trace alone does **not** prove that a player can perceive or use a mechanic.
- Player kingdoms must use equivalent economic/military rules where intended. Interventions need choices, cost and a resulting state change.

The `outcome_probe.py` scorecard measures *real* conquest, construction, investment and war/recruitment churn. It flags suspicious loops, never requires wars or conquests in every seed, and never treats raw event volume as entertainment.

## Candidate baseline gate

- All build and policy audits green, no identified critical economic/military invariant break, and no save/load regression.
- Reproduced high-impact deadlocks/loops are prevented or recoverable with actual options AI uses, without minting money, soldiers, territory or impossible diplomatic relations.
- A minimum of three independent medium-horizon worlds plus longer full-length checks on the **same source candidate** show variety without systemic strategic paralysis; capture enough evidence to explain unfavorable outcomes. Never assume identical seed means identical world when UUID-driven setup differs.
- Inspect one or more **client-side playability scenarios**: a player can actually discover relevant faction changes and influence them through existing UI / world interactions. Real server-only tests cannot close this gate.
- Performance and trace overhead bounded; remove duplicated state/scan mechanisms and invisible complexity instead of adding more systems just to improve a simulator metric.
- Preserve the already-liked playable snapshot for rollback. Present a candidate branch/PR and evidence to the user **before merging into main**.

## Stop conditions for feature work

A proposed mechanic without a specific plausible player-visible or strategy-changing consequence should not be added just because we can simulate it. Prefer simplifying the simulation or exposing an existing consequence. Fix severity comes before simulation length; the final goal is a playable release, not perpetual tweaking.
