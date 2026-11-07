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
| `border_cluster_12.json` | Eight kingdoms each start with 12 contiguous-ish real holdings, close legal borders, some bilateral wars | 50–100 cycles |
| `stress_32_each.json` | Eight kingdoms at the 32-holding ceiling, 256 real registered claims; test economy, holding cap, war, and scalability | 20–50 cycles |

These are **starting configurations**, not expected outcomes. Do not force kingdoms to annex, sack, raze, win, grow or prosper. Unexpected strategic failure is allowed; invalid state, resource duplication, loops and inability to act on available good options are regressions.

## How a run works

1. Set `source_sha`, `seed`, `cycles`, and `scenario_file` in the test branch's `ci/realmforge/test_request.json`.
2. A push to this isolated test branch triggers the existing real NeoForge server CI workflow.
3. CI checks out the **exact** pinned gameplay commit, copies the test-only scripts and fixture JSON into a disposable runner clone, and injects test-only RCON fixture commands into that clone.
4. The runner boots a fresh superflat Minecraft world and establishes the *same original eight-kingdom Quickstart* identities and cultures.
5. Before fast-forwarding, `scenario_lab.py` validates the entire command plan, applies it via RCON to the **real server authority**, and independently inspects each kingdom's actual holdings, treasury, growth, war weariness and field-company count. Invalid instructions abort rather than silently substituting mock state.
6. The runner executes the genuine mod fast-forward engine. It captures all native trace artifacts and `SCENARIO_APPLIED.json` with source commit, world seed, fully expanded fixture, observed starting state and a SHA-256 scenario fingerprint.
7. The original quickstart-specific fingerprint assertion is run for baseline benchmark requests **only**. A custom scenario deliberately changes those holdings, so requiring the vanilla Quickstart capital positions would produce a false failure.

### Comparison discipline

Always compare like with like: **gameplay SHA + world seed + full scenario SHA-256 + run environment + cycle count**. Separate control and candidate runs must use identical scenario input and equivalent build/test drivers. Store the full artifact rather than judging solely from conquest count. Short targeted tests complement, rather than replace, randomized long-horizon eight-kingdom Quickstart regressions.

## Known limits / future opportunities

- The first version starts from the existing **eight unique cultures and eight named kingdoms**. It does not presently create arbitrary additional cultures or factions (the current production manager also caps cultures at eight).
- Manual infrastructure fixtures restore legitimate *saved buildings and their real effects* but are test-only grant operations; they do not simulate paying the build cost before cycle zero.
- Custom positioning is constrained by the current real `ClaimEvents` safety clearances; one cannot overlap genuine full claim footprints or instantly place physical banners.
- For now initial army placement uses the existing regiment creation / home position logic. Future tests may need targeted multi-army waypoint orders, initial owner transfers for ancestral reclamation, treaty/campaign commitments, more varied terrain, or dedicated player/physical siege tests. Those should be added as verified scenario actions rather than bypassing game invariants.
- Very dense 256-hold worlds may take longer and stress existing holding/tower processing; test short first, then increase cycles deliberately.
- Fixture-level inspect commands validate economy/holding counts; detailed war, infrastructure and geographic state should additionally be verified against the real `SNAPSHOT_*_START.json` NBT and time-series before declaring any scenario analytically sound.

This is an **experimental testing capability only**, not a public mod feature or a change to the K3 baseline.
