# Banner Claims Strategic Coherence — 1,000-Cycle Battlefield Review

**Input:** `2026-11-04_04-54-31_86efed79.rar` (latest user-supplied simulation). **Study basis:** 1,003 full-state archives including 1,001 distinct cycle states (initial state plus cycles 1–1,000); 62,874 structured timeline records. Regiments and holding positions below are recorded Minecraft X/Z coordinates, with distances measured by straight-line Euclidean separation. Movement within one strategic cycle is not fully recorded.

## Overview

| Metric | Observation |
|---|---:|
| Distinct war episodes | 9, last new war cycle 374 |
| Holding ownership changes (captures) | 10, last cycle 376 |
| Holdings at start → finish | 8 → 17 |
| Final field regiments | 21, 187 soldiers |
| Final garrisons | 101 soldiers |
| Last observed regiment position change | Cycle 529 |
| Final active wars, sieges, routes, treaties | 0 each |
| Final combined treasury | 3,446 emeralds |

## 1 — The battlefield is episodic, not continuously contested

Nine wars occurred in four clusters (cycles 63–90, 170–296, 366–377). No new war began after cycle 374, and no holding was captured after cycle 376. After cycle 529, there are **no regiment position changes** in the remaining 471 cycle-to-cycle snapshots. At cycles 600 and 1,000, every surviving field regiment lies within **128 straight-line blocks** of a friendly holding. The majority are stationed about **90–96 blocks** from their closest friendly holding. At cycle 1,000 all 21 have `TERRITORY` orders. Thus the later world is spatially garrisoned, not actively maneuvering.

**Sampling qualifier:** 19,137 of 19,281 recorded regiment-by-cycle observations (99.25%) show `TERRITORY`, dominated by long peaceful periods. This does **not** imply that most combat-time orders were `TERRITORY`.

## 2 — Three wars had no visible attacking deployment

| War, cycles | Nearest attacking regiment to target-side foreign holding | Offensive/muster/relief snapshots from attacker | Attacker position changes during episode | Outcome |
|---|---:|---:|---:|---|
| Mournhollow → Ashenreach, 63–66 | 2,506 blocks | 0 | 0 | Peace; no capture |
| Eastfold → Grukmar, 84–90 | 2,683 blocks | 0 | 0 | Peace; no capture |
| Mournhollow → Ashenreach, 170–172 | 1,765 blocks | 0 | 0 | Peace; no capture |

The declaration logic identified a target, but the campaign machinery did not visibly deploy an attacking regiment. Peace entries explicitly cite a lack of conquerable objectives. This strongly suggests a **declaration-to-campaign feasibility gap**: deciding a war is worth starting isn't the same as assigning executable orders. It remains possible that sub-cycle movements occurred unrecorded, but there were no corresponding sampled offensive/muster/relief orders.

## 3 — Actual engagements involve weak garrisons, short-range assaults, and competing relief columns

**Cycle 173, southern theatre (Aeloria vs Ashenreach):** Aeloria 1st (8 soldiers, X 3,298 / Z −3,318) sits **69 blocks** from Meadowriftwall Watchfort (garrison 1). Aeloria 4th (8 soldiers, X 2,510 / Z −3,069) sits **80 blocks** from Blackrockaltar Citadel (garrison 0). Ashenreach 2nd (8 soldiers, RELIEF, X 2,619 / Z −3,019) is only **120 blocks** from Aeloria 4th. Ashenreach 1st and 3rd advance on Meadowriftwall from the east as relief forces. Nevertheless Aeloria captures Meadowriftwall at cycle 174 and Blackrockaltar at 176. This is an actual tactical contest with observable responding troops, not a scripted ownership flip.

**Cycle 199, southern counterattack:** Ashenreach 3rd (9 soldiers, MUSTER, X −266 / Z −7,647) is **95 blocks** from Aeloria-held Stoneghostlight Gatehouse (garrison 0). Ashenreach recaptures Stoneghostlight and Blackrockaltar at cycle 200. Meadowriftwall is retaken at cycle 250. These are distinct recapture efforts, not passive reconciliation.

**Cycles 367–370, eastern theatre (Eastfold vs Greenwarden):** Eastfold 6th is at the centre of Greenwarden's Fordcrown Watch at cycle 367; its garrison is 2. Greenwarden 1st approaches within about 114 blocks with a RELIEF order. Both sides capture a frontier holding at cycle 368, and both holdings are recaptured by cycle 370. At 369, Eastfold 2nd and 9th operate **101 and 103 blocks** from Greenwarden-held Grimharbour Border Keep (garrison 6), while Greenwarden 7th operates **56 blocks** from Eastfold-held Fordcrown Watch. This is the clearest measured two-sided tactical front of the simulation.

**Cycles 375–376, northern theatre (Greenwarden vs Saharim):** Greenwarden 7th (9 soldiers, X 5,064 / Z 2,658) is directly on Saharim's Lostriftwall Fortlet, whose **garrison is 0**. Saharim 2nd (3 soldiers, withdrawing) is **211 blocks** from the attacker; Saharim 3rd remains at the capital approximately **1,061 blocks** from the besieged holding with a RELIEF target. The holding falls at cycle 376. Physical defenders existed elsewhere in the kingdom, but were not on-site when the siege completed.

These examples show why aggregated kingdom troop counts do not describe local hold defense. A defending kingdom may have significant soldiers and still expose a poorly supported holding.

## 4 — The long-term military freeze correlates with financial deadlock

At cycle 1,000, **seven of eight** kingdoms report exactly equal recurring income and upkeep. Their treasuries remain exactly unchanged between cycles 600 and 1,000. Consequently, when a treasury is below the reserve-plus-investment requirement, it cannot naturally save enough to break out of that state.

Examples from final kingdom state: **Saharim** earns 48 and pays 48 per cycle, holds 220 emeralds, and reports that its cheapest infrastructure investment needs 215 additional emeralds plus a 220 reserve/runway. **Greenwarden** earns 116 and pays 116, holds 184, with a cheapest upgrade costing 160 plus a 220 reserve/runway. **Mournhollow** earns and pays 16, holds 246, and needs 160 plus a 120 reserve. **Grukmar** alone has positive net income (+6) and 2,091 emeralds but explicitly defers a holding upgrade because its score 3.1 falls below a 9.8 hurdle.

A key consequence: meaningful war preparation, reinforcement, economic development and territory expansion compete with fixed upkeep and safety reserves. The log shows no renewed wars after cycle 377, even though the surviving armies remain in place.

**Interpretation, not proven singular cause:** The late-game equilibrium likely reflects *both* an investment/upkeep trap and overly restrictive strategic opportunity selection. A diagnostic simulation that lowers reserves for one kingdom or provides an explicit funded operational objective would help distinguish these causes.

## 5 — Final force distribution, cycle 1,000

| Kingdom | Holdings | Field regiments | Field soldiers | Garrison soldiers | Emeralds |
|---|---:|---:|---:|---:|---:|
| Saharim | 1 | 2 | 13 | 7 | 220 |
| Greenwarden | 3 | 2 | 20 | 16 | 184 |
| Eastfold | 4 | 4 | 32 | 18 | 220 |
| Grukmar | 2 | 3 | 30 | 18 | 2,091 |
| Khazrad | 1 | 3 | 30 | **0** | 129 |
| Aeloria | 1 | 3 | 22 | 12 | 188 |
| Mournhollow | 1 | 1 | 10 | 10 | 246 |
| Ashenreach | 4 | 3 | 30 | 20 | 168 |
| **Total** | **17** | **21** | **187** | **101** | **3,446** |

**Geographic flashpoints still visible at cycle 1,000:** Ashenreach's Stoneghostlight Gatehouse is about **697 blocks** from the nearest Aeloria field positions at Drakeanvil, and Aeloria's closest regiments are about 697 blocks from that foreign hold. Greenwarden's Lostriftwall Fortlet is approximately **1,061 blocks** from Saharim's Ravinehaven, and Greenwarden maintains a cavalry regiment within 90 blocks of the captured frontier holding. The Eastfold–Grukmar frontier is wider: the nearest Eastfold field regiment sits about **1,938 blocks** from Grukmar's Shieldmount Border Fort. These are static geographic tensions, not current wars.

## 6 — Targeted investigation priorities

1. **Require an executable operational plan before (or immediately after) a war declaration.** In particular, distinguish "valid strategic ambition" from a war with actual deployable troops and reachable objectives. Keep personality-based risk tolerance.
2. **Audit relief timing and local force strength**, rather than global soldier counts. Determine how quickly garrison-zero holdings fall and whether nearby field companies can meaningfully respond. Do not automatically slow conquest.
3. **Break the economic investment deadlock without restoring passive chunk income**: explicitly budget surplus for first productive upgrades, evaluate force upkeep against income-producing capacity, and add a recovery choice when net income is zero and every planned investment is blocked.
4. **Review late-game action selection and mission creation:** seven static treasuries, no maneuvers after cycle 529, no wars after cycle 377, and no trade routes or treaties at any recorded strategic snapshot.
5. **Keep the battlefield recorder spatially explicit:** record war episode IDs, named target holding, committed regiments, arrival estimates, in-transit relief forces, and why an available regiment was not dispatched. This makes the next investigation faster and more conclusive.

## Methods / evidence boundary

The companion **interactive HTML replay** allows cycle 0–1,000 selection, pan/zoom, and selection of holdings and field regiments. The **CSV data package** contains 19,281 regiment-position records, all holding states, and event chronology. Each coordinate represents a field-company anchor or hold centre, **not the position of every individual soldier**. Garrison personnel are summarized as the holding's soldier count. Distances are planar straight-line Minecraft block distances, not pathfinding distances, travel times, combat range, or proof of an actual battlefield encounter. No new Minecraft simulation was run for this analysis.
