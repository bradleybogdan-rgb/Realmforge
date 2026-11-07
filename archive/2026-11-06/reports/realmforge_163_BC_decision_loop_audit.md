# Realmforge 1.6.3 — B/C/D/E real-server recovery & decision-loop audit

**Status:** investigation and isolated experimental patches; no merge into `main`. All numbers below are taken from actual NeoForge KingdomSimulationDebugger output unless explicitly marked as interpretation or a pending test.

## Production data reviewed

- Variant B, source commit `f413e768aeb687d4984e3e6e1a3833575e612769`, [five × 1,000-cycle real NeoForge workflow](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42315721401). Eight NPC kingdoms, fixed world seed list 424242, 901191, 713317, 119933, 583579. **40/40 positive ending treasury**; this alone is not a permanent-deadlock guarantee.
- Variant C, source commit `23b4fc31e086e93038187baadab4ff8cbf7dfb35`, adds a one-line war-futility fix preventing stale campaign evaluations from counting as proof of viable offensives. Its [five × 1,000-cycle matched-world suite](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42319769870) was **still running when this investigation was prepared**. An independent 300-cycle C run for seed 901191 passed; do not call the five long runs complete until their artifacts are verified.

## Finding A: active posture thrashing

Production source `NpcKingdomManager.assessGrandStrategy` accepts an emergency posture *or* accepts an exit from an emergency posture regardless of `postureLockUntil`:

```java
boolean accepted=emergency||oldEmergency||k.grandPosture.equals("ASSESSING")||now>=k.postureLockUntil;
```

This makes `DEFENSIVE WAR -> OFFENSIVE WAR -> DEFENSIVE WAR` transitions possible multiple times within a strategic cycle as temporary threat scans fluctuate. Verified in B: seed 713317 Ashenreach, **11** transitions in each of several consecutive cycles ~912–917. Across B seed 713317 there were 1,114 unprefixed `MILITARY OPERATIONAL POSTURE ->` history events, with at least 49 `(kingdom,cycle)` pairs containing 3+ transitions. C 300-cycle seed 901191 still showed up to eight transitions in a cycle; the C peace fix does not fix this.

**Experimental Variant D**, source commit `d7b5339a583269af03be15872051dcaf9206d29e`, removes unconditional `oldEmergency` override. New emergencies still take effect immediately; leaving emergency must respect the existing 6,000-virtual-tick doctrine lock. Only one source file changed, 4 added lines / 2 removed. A [real 300-cycle CI test](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42320836866) was launched; its outcome must be examined before acceptance. Require **zero repeated multiple transitions within the same strategic-cycle boundary** unless a real new emergency occurs. Keep threat entry instantaneous.

## Finding B: emergency bankruptcy is avoided, but proactive recovery can be blocked

In B seed 713317, Saharim ends with **treasury 102, income 26, upkeep 27, net −1**. Its last 20 financial cycles show an exact 1-emerald-per-cycle decline in peacetime. It owns **one 3×3 capital**, two productive Tier-I buildings (`FARMS`, `MARKET`), **zero garrison soldiers**, and four real virtual field regiments. Three are `MUSTER`; the fourth is `WITHDRAW`. The saved `economicStagnationCycles` counter is already 12, so the kingdom knows the economy is not recovering. Of the three `MUSTER` regiments, one sits **96 blocks** from its own capital (3320, 1288); two are approximately **5,000 blocks** away and should not be silently disbanded.

`NpcKingdomManager.optimizeFieldArmy` has a conservative candidate filter that excludes *every* `MUSTER`/`WITHDRAW` order even when a company has no campaign objective and is at a safe home holding. Thus, on this exact state, the AI may remain in slow decline until its treasury is exhausted, at which point the separate `demobilize` bankruptcy operation can act. This is not a currently confirmed permanent deadlock, but it is a genuine anti-recovery decision blockade.

**Experimental Variant E**, source commit `79a45cc26cd9d45df98cb93e7735819b0a63a8ec`, stacks on D. It permits an otherwise eligible `MUSTER` unit during **peacetime financial recovery only when** it is nonengaged, nondeployed, has no objective, no saved detour, shares the dimension with its own claimed home, is within 192 blocks, no hostile forces are nearby, and the existing peacetime cooldown is satisfied. It still protects `WITHDRAW`, `RETURN`, all committed attacks and distant `MUSTER` regiments. It preserves one-company-per-cycle demobilization and the rehire cooldown. [Real 300-cycle E run](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42321283085) was launched, but independent forced-state verification is still needed: ordinary 300-cycle tests may not produce Saharim's late-game state.

## Finding C: large empire surplus is identifiable, not necessarily a treasury bug

In B seed 119933, Greenwarden owned **32 holdings** by cycle 600 (the current source's expansion cap). Its economy continued to invest and reached an approximately stable financial-plan revenue **4,115**, recurring expense **2,736**, surplus **+1,379 per cycle** around cycle 800. Treasury grew from roughly 63,500 at cycle 800 to **339,356** at cycle 1,000, consistent with a large, sustained surplus over 200 cycles. This suggests economy scaling and a lack of compelling spending opportunities at maximum territory rather than unsupported treasury creation. The existing five-seed reports have zero unexplained treasury reconciliation amounts. Do not globally nerf capital income to address rich empires while weak capitals are still being stabilized.

## Finding D: identical world seed is not a bit-for-bit strategy replay

Both B and C quickstart placement for seed 901191 used the same capital coordinates, but the selected capital names differed; production kingdom IDs use `UUID.randomUUID()` and names/personalities depend on other random sources. Use same-seed **cohort** statistics rather than claiming deterministic A/B of every kingdom choice. Establish deterministic AI identifiers/RNG through an opt-in CI mode only, and verify same-build replay first, before attributing small differences to code changes.

## Verification and release blockers

1. Verify D and E compilation, real-server run completion, and actual posture/force transitions. Check that no genuine emergency defense is delayed and no mustering near hostile threats is dismantled.
2. Repeat adversarial **late-game, cash=102, net=−1, three MUSTER + one WITHDRAW** recovery fixture on production AI over >=120 cycles; inspect candidate acceptance and spending. The normal quickstart seed does *not* substitute for this fixture.
3. Inspect all five 1,000-cycle C traces; evaluate peace, zero-cash streaks, 20+-cycle declining net, overexpansion, and infrastructure + hiring/demobilization reversals.
4. For any candidate promoted to 1.6.3, rerun the five 1,000-cycle suite and the bankruptcy/fort/claim/siege save-reload fixtures. `main` remains untouched.