# Realmforge real-server scenario lab (isolated testing branch)

**Purpose:** investigate concrete strategic AI hypotheses using the **actual NeoForge 1.21.1 Minecraft simulation**, without waiting hundreds of default Quickstart cycles for a rare situation to occur organically.

This lab extends the disposable CI-only testing harness. **No scenario controls are compiled into the playable Realmforge gameplay commit.** Source code remains pinned to an exact 40-character SHA in `test_request.json`, and the existing strategic AI, economy, siege and diplomacy implementations execute unchanged. The ordinary **eight random-spaced Quickstart** benchmark remains the default when `scenario_file` is absent.

## Available controls

A scenario is a JSON file under `ci/realmforge/scenarios/`. There are two safe modes:

- **`"template": "operations"`:** a declarative ordered list of edits, including moving founding capitals, registering additional *real saved NPC claims*, setting treasury, growth, war weariness, garrisons, reserves, regiment companies, existing holding infrastructure, diplomatic scores, and declared wars or peace. This is the most general way to construct small tactical, regional or economic tests.
- **`"template": "cluster_grid"`:** densely place **all eight existing NPC kingdoms**, each with 1 to 32 legal holdings, using an explicit physical grid spacing (at least 640 blocks). Set common treasury/growth/starting regiment values, then add specific changes or war declarations in `after_setup`.

Supported operations take these token-array forms:

```json
["move", "Saharim", 20008, 20008]
["hold", "Saharim", 20008, 20808]
["treasury", "Saharim", 25]
["growth", "Saharim", 200]
["growthmilli", "Saharim", 400]
["weariness", "Saharim", 75]
["garrison", "Saharim", 1, 3]
["reserve", "Saharim", 1, 80]
["army", "Saharim", 0, 2]
["infra", "Saharim", 1, "ADMIN", 2, "treasury"]
["relation", "Saharim", "Khazrad", -80]
["war", "Saharim", "Khazrad"]
["peace", "Saharim", "Khazrad"]
```

Physical coordinates must be chunk-centre `16n+8` positions. All new holdings use **the normal claim registration and separation protections**; physical terrain and ownership checks are not bypassed. The 32-hold cap and regiment deployment constraints are enforced by the real game, not simulated in Python. Existing player-claim data and player inventories are not edited.

Starting troops, buildings, wealth, war and ownership changes are **fixture setup**, not strategic AI actions. They are recorded explicitly; subsequent outcomes must be attributed to *the AI after the start*, not to this setup.

## Bundled scenarios

| Scenario file | Purpose | Suggested simulation |
| --- | --- | --- |
| `two_vs_one.json` | Two kingdoms attack a third at close range, uneven garrisons and armies | 80–100 cycles |
| `poor_frontier.json` | Financially distressed kingdom attacks a rich enemy's developed outpost | 50–100 cycles |
| `border_cluster_12.json` | Bare 12-hold clusters: useful for discovering economic stress, NOT a controlled annexation comparison | 50–100 cycles |
| `border_cluster_12_funded.json` | 12 developed holds per kingdom with real Tier II farms and bazaars and large initial reserves: remove empty-holding insolvency confound | 50–100 cycles |
| `stress_32_each.json` | Eight kingdoms at the 32-holding ceiling, 256 real registered claims; test economy, holding cap, war, and scalability | 20–50 cycles |

These are **starting configurations**, not expected outcomes. Do not force kingdoms to annex, sack, raze, win, grow or prosper. Unexpected strategic failure is allowed; invalid state, resource duplication, loops and inability to act on available good options are regressions.

## How a run works

1. Set `source_sha`, `seed`, `cycles`, and `scenario_file` in the test branch's `ci/realmforge/test_request.json`.
2. A push to this isolated test branch triggers the existing real NeoForge server CI workflow.
3. CI checks out the **exact** pinned gameplay commit, copies the test-only scripts and fixture JSON into a disposable runner clone, and injects test-only RCON fixture commands into that clone.
4. The runner boots a fresh superflat Minecraft world and establishes the *same original eight-kingdom Quickstart* identities and cultures.
5. Before fast-forwarding, `scenario_lab.py` validates the entire command plan, applies it via RCON to the **real server authority**, and independently inspects each kingdom's actual holdings, treasury, growth, war weariness and field-company count. Invalid instructions abort rather than silently substituting mock state.
6. The runner executes the genuine mod fast-forward engine. It captures all native trace artifacts and `SCENARIO_APPLIED.json` with source commit, world seed, fully expanded fixture, observed starting state, a **source-neutral scenario SHA-256** for A/B matching, and a separate **execution SHA-256** including tested source and observed values.
7. The original quickstart-specific fingerprint assertion is run for baseline benchmark requests **only**. A custom scenario deliberately changes those holdings, so requiring the vanilla Quickstart capital positions would produce a false failure.

### Comparison discipline

Always compare like with like: **gameplay SHA + world seed + full scenario SHA-256 + run environment + cycle count**. Separate control and candidate runs must use identical scenario input and equivalent build/test drivers. Store the full artifact rather than judging solely from conquest count. Short targeted tests complement, rather than replace, randomized long-horizon eight-kingdom Quickstart regressions.

## Known limits / future opportunities

- The first version starts from the existing **eight unique cultures and eight named kingdoms**. It does not presently create arbitrary additional cultures or factions (the current production manager also caps cultures at eight).
- Manual infrastructure fixtures restore legitimate *saved buildings and their real effects* but are test-only grant operations; they do not simulate paying the build cost before cycle zero. `economy_template: productive` supplies real Tier II tenant farms and bazaar on each grid holding, respecting actual slot limits. Bare 12-hold kingdoms can bankrupt themselves before having any meaningful border warfare; use the funded variant to control for that confound.
- Custom positioning is constrained by the current real `ClaimEvents` safety clearances; one cannot overlap genuine full claim footprints or instantly place physical banners.
- For now initial army placement uses the existing regiment creation / home position logic. Future tests may need targeted multi-army waypoint orders, initial owner transfers for ancestral reclamation, treaty/campaign commitments, more varied terrain, or dedicated player/physical siege tests. Those should be added as verified scenario actions rather than bypassing game invariants.
- Very dense 256-hold worlds may take longer and stress existing holding/tower processing; test short first, then increase cycles deliberately.
- Fixture-level inspect commands validate economy/holding counts; detailed war, infrastructure and geographic state should additionally be verified against the real `SNAPSHOT_*_START.json` NBT and time-series before declaring any scenario analytically sound.

This is an **experimental testing capability only**, not a public mod feature or a change to the K3 baseline.

## Verified real-Minecraft integration evidence (November 7, 2026)

Each test used **the same exact pinned V5 gameplay source** `dba617ff806e03820818164b084c8be999298283`. The disposable CI harness is separate from it.

| Fixture | Genuine NeoForge GitHub workflow | Setup proof | Game result |
| --- | --- | --- | --- |
| Two-on-one neighbour battle | [42361197681](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42361197681) | 20 independently acknowledged fixture commands; 11 actual holdings; 5 real initial field companies; 8 inspected kingdoms | **PASSED 80/80 cycles, clean shutdown**; two Saharim sacks of Khazrad's custom-built vulnerable outpost, one unrelated raze |
| Eight close 12-hold kingdoms, **bare** | [42361368175](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42361368175) | 124 real fixture commands; **96 registered holdings** in 8 kingdoms; 16 field companies | **PASSED 55/55 cycles, clean shutdown**; 0 conquests. All 8 starting treasuries (2,000) drained to zero by cycle 55. This is a **negative control/economic stress**, not evidence that close borders prevent annexation |
| Maximum 32 holdings per kingdom | [42361493119](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42361493119) | 282 real fixture operations; **256 registered holdings** in 8 kingdoms, 8 field companies | **PASSED 20/20 cycles, clean shutdown**; liveness at cap demonstrated, not long-run solvency |
| Developed, funded border alternative | [42361773252](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42361773252) | Real productive holdings and budget reserves | Test launched; result requires separate inspection |
| Bankrupt attacker versus wealthy frontier | [42361914384](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42361914384) | Initial 25-emerald/62-fatigue attacker vs 6,000-emerald defender, both with two nearby holds; exact initial inspected | **PASSED 65/65 cycles**, clean shutdown; Khazrad annexed Saharim's weak outpost at cycle 24, and a separate realm razed another holding at cycle 53; the deliberately poor attacker did not magically win |
| Unmodified standard Quickstart control | [42361838180](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42361838180) | No custom fixture; original Quickstart-only fingerprint ran; eight kingdoms | **PASSED 20/20 cycles**; original start fingerprint `c23877b1…` precisely matched the independent verified K3 seed-583579 benchmark (`comparison_k3-583579.zip`) despite the different tested gameplay source |

The *actual* `SCENARIO_APPLIED.json` contains the applied commands, separate per-kingdom observed counters, the full source/seed and SHA-256. The **real** `SNAPSHOT_00001_START.json` was additionally inspected for the two-on-one test: capitals and second outposts were precisely at the manually requested positions, and the three highlighted kingdoms had exactly the requested treasury values. The 80-cycle native `EVENT_TIMELINE.jsonl` then recorded two Saharim assaults resulting in sack of Khazrad CI Hold 1 at cycles 20 and 29, both with real treasury debits/credits (92 and 77 emeralds respectively). This confirms *the controlled scenario influenced the actual strategic simulation*, not merely a mock output.

### Causality warning

`border_cluster_12.json` deliberately added a dozen bare claims per kingdom without productive infrastructure. The resulting universal insolvency is expected when initial income cannot cover administrative/holding costs. The right experiment for **geographic annexation** is `border_cluster_12_funded.json`, not an arbitrary annexation bonus or forced conquest quota. This is exactly why parameterized scenarios improve debugging: they make unrealistic starts and confounders explicit.

### Example: custom scenarios reveal the unexpected

In the intentionally disadvantaged-faction setup, **the better-funded target counterattacked and annexed the poor attacker's outpost**. That is a legitimate, causally interesting result. The purpose of a scenario is to control *initial conditions*, **not force a desired outcome**. A follow-up test could reposition a stronger invading company closer to the target or alter one variable at a time; the observations then distinguish tactical constraints from decision-policy errors.

### Ordinary Quickstart regression verification

A separate 20-cycle run with `scenario_file` absent succeeded in the new runner. Its real saved start-state SHA-256 **exactly equals** the original paired K3 world fingerprint at the same seed (`c23877b1ebcfb3aaab44a019aae43a7c0b7129ceb03f4384fba70e80ae360e13`). The optional scenario capability therefore does **not** shift the default deterministic 8-kingdom benchmark.

### Source-neutral scenario identity regression verified

[GitHub Actions run 42362182458](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42362182458) **PASSED 10/10 genuine NeoForge cycles** with clean shutdown using the exact two-on-one scenario plan. Its new source-neutral **scenario plan SHA-256** (`555d515695e7644fcb0b7029ee74def9cbd19474fd57ad6ae69992f28b507ae4`) was independently recomputed from the original successful 80-cycle run's exact expanded plan and **matched perfectly**. The separate `execution_sha256` incorporates pinned gameplay source and actual inspected state, so A/B comparisons can distinguish identical fixtures from differing source outcomes.

The scenario runner is therefore validated in all three layers: (a) real configuration control, (b) actual Minecraft strategic fast-forward, and (c) stable, reusable scenario identity across test runs.
