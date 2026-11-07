# Realmforge integrated release gates — staged development, not merged

Date: 2026-11-07. This is a **development-only integration candidate**; no merge, release, deployment, or changes to stable K3 `main`.

## Integration baseline and provenance

Branch: `development/realmforge-integrated-feudal-economy-military-v1`, based on `development/realmforge-player-conquest-parity-v1` at `bea7dc1f241e7790afa5fc13d012207edb1439f5`, which descends through draft PR #19 (autonomy), draft PR #18 (vassalage), and draft PR #14 (conquest outcomes). This ensures subsequent changes are tested against the full latest gameplay branch rather than an older vassalage-only SHA.

Previously verified [real server evidence and instrumentation findings](https://github.com/bradleybogdan-rgb/Realmforge/blob/development/realmforge-vassalage-phase2-foundation/docs/testing/REALMFORGE_TARGETED_FEUDAL_ECONOMY_ARMY_TESTS_2026-11-07.md) must be incorporated into final release documentation; note that PR #18 received documentation commits *after* its dependent PRs branched.

## Started now: reciprocal defensive feudal obligation

Gameplay commit: [`b51130afb50924d46199e43ce929be63fffa9a31`](https://github.com/bradleybogdan-rgb/Realmforge/commit/b51130afb50924d46199e43ce929be63fffa9a31).

In `NpcKingdomManager.vassalProtectionCycle`, an NPC subject now responds when **an outside kingdom actually started a war against its overlord**, using the previously saved `DiplomacyManager.initiatedWar` record. Existing liege protection is also restricted to defensive wars rather than supporting every subject-initiated offensive war. The original four-strategic-cycle subject obligation cooldown is retained and shared across both directions; lawful `declareWar(..., false)` checks formal treaties and truces; no soldiers or emeralds are minted or transferred. Both directions emit distinguishable real-event telemetry, including whether a war could lawfully be joined.

[65-cycle real NeoForge reciprocal defense regression](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42406515039) on separate testing branch `testing/realmforge-integrated-feudal-defense-v1` pins the exact gameplay SHA above. It replays two independently instantiated subject/liege/victim triangles: third party attacks a subject, and another third party attacks an overlord. It requires actual joined-war events for both `VASSAL_PROTECTION_CALL` and `VASSAL_SUBJECT_DEFENSE_CALL`, a clean saved-state graph, zero feudal warnings, and the existing treasury audit. **Outcome: first 65-cycle run PASSED** ([run 42406515039](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42406515039)), with one joined liege-to-subject defense call and three joined subject-to-liege calls, 65/65 cycles, 753 emeralds of tribute with no unexplained treasury delta, and zero saved-graph or event-level feudal warnings. However, event history revealed at least two subject-to-liege calls aligned with politically logged wars in which the *liege*, not the threat, was recorded as aggressor. This invalidates any claim that defensive-only behavior was fully proven. Root cause confirmed in production source: the political-war caller selected `aggressor=a or b` but always sent `declareWar(server,ak,bk,false)` in unordered pair order, causing incorrect persisted `warInitiators` whenever `b` attacked `a`. The feudal policy was reading the saved wrong initiator.

**Fix on integration branch:** [`ce639829035cdf9deb2a102719a340de3f4c3ce9`](https://github.com/bradleybogdan-rgb/Realmforge/commit/ce639829035cdf9deb2a102719a340de3f4c3ce9) changes the war declaration caller to send the chosen aggressor key first, preserving the real directional identity without changing the symmetric war pair or minting units/resources. This also improves other consumers of `DiplomacyManager.initiatedWar`, such as defensive intervention decisions. **Tests launched:** [65-cycle both-ways defense retest](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42408004464) pinned to fixed SHA, and [12-cycle negative overlord-offense regression](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42407913394) pinned to the preceding SHA. Treat both as unverified until actual logs and assertions are examined; the latter is a counterfactual control and may need a corrected-SHA rerun.

### Follow-up: saved war-initiator and sibling-subject protection (in progress)

Real [65-cycle corrected-initiator simulation](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42408004464) pinned to `ce639829035cdf9deb2a102719a340de3f4c3ce9` **passed**: 65 cycles, reciprocal protection observed, 530 emeralds tribute paid, zero event-level and saved-graph feudal warnings, zero unexplained treasury changes. Compared to the prior run, there were no detected same-cycle subject calls in which the political war history named the liege as the aggressor; this is strong confirmation of the directional-identity fix, though dynamic wars produce different downstream histories.

The [12-cycle offensive-war negative control](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42408206966), also pinned to `ce639...`, **passed**: Khazrad explicitly started a war against Eastfold and its direct subject Saharim received **zero** `VASSAL_SUBJECT_DEFENSE_CALL` events. The subject's saved overlord and 16 emeralds of conserved tribute were verified.

**New observation in the corrected 65-cycle run:** As Khazrad gained multiple direct subjects, the event timeline showed repeated rejected `VASSAL_PROTECTION_CALL` attempts targeting Saharim, another direct subject of Khazrad, and subject defense calls toward fellow sibling subjects. Such internal vassal wars are not external invasions and cannot be solved by a liege declaring an ordinary war against its own subject. The repeated attempts consumed obligation cooldowns without meaningful help. This is a separate interaction bug from the initiator issue.

**Small gameplay guard:** [commit `494f6df5ab0f806bec733dc6df9bc4a4046b70b8`](https://github.com/bradleybogdan-rgb/Realmforge/commit/494f6df5ab0f806bec733dc6df9bc4a4046b70b8) skips same-overlord direct subjects as external threats in BOTH reciprocal protection loops. It does not erase sibling conflicts or create free troops/wealth; decisions about arbitration or enforcement between feudal peers remain future policy design.

Additional pinned-source real NeoForge tests:
- [65-cycle full reciprocal protection retest, v3](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42408478879), both directions and saved state on `494f6df...`.
- [12-cycle two direct subjects at war](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42408531233), zero protection calls allowed; explicit internal-conflict fixture on `494f6df...`.

**These last two runs were pending when this section was written and must not be called passing without checking workflow assertions and actual server artifacts.**

### Defense audit still required before calling feature stable

- Independently demonstrate that a war **started by a liege** does not force its subject into the same offensive war.
- Verify treaty/truce refusal is respected (failed obligation is not interpreted as a successful declaration), and vassal/liege never wage an ordinary war against each other.
- Verify no repeated declarations or opportunistic four-cycle cascades; test fresh save/load and lawful independence transitions.
- Observe real company orders, casualties and battle engagement instead of claiming join-war telemetry proves soldiers arrived or fought.
- Treat NPC-only headless tests as insufficient to validate player siege/client GUI or 2D LOD.

## Sibling subjects as a single feudal political bloc — new design, under test

At user request, kingdoms with the same direct overlord are politically allied while that UUID relationship exists. This is an **effective internal alliance**, not a fabricated signed defensive-alliance treaty or a permanent modification of their saved diplomatic score. They keep their distinct kingdom identities, titles, opinions, histories, holdings, equipment and treasuries, and ordinary external diplomacy.

**Gameplay commits on the isolated integration branch:**

- [`de28d96fdfef5d80b4e4be1bc752bbee823b3389`](https://github.com/bradleybogdan-rgb/Realmforge/commit/de28d96fdfef5d80b4e4be1bc752bbee823b3389): extend the one-hop `feudalLinked` guard to siblings, prevent intra-bloc ordinary war/conquest, enforce peace for historical sibling wars when a common liege forms, suppress hostile border/opportunity friction, embargoes, covert intelligence, trade shutdowns, foreign-policy sanctions and proxy-war sponsorship against siblings. Signed routes still require real access, income, setup funds and recurring upkeep, but historical negative opinions do not automatically bar lawful internal trade. Existing paid hostile foreign commitments close without refunds. Opinions and ancestral holdings remain recorded and can matter after independence.
- [`60d103676c387fb4717a4a8d5219aa73777f0603`](https://github.com/bradleybogdan-rgb/Realmforge/commit/60d103676c387fb4717a4a8d5219aa73777f0603): treat feudal peers as allies for combat/entity ownership, public `kingdomStatus` and HYW owner-relation synchronization. Explicit formal alliances are still reserved for signed, paid treaties. Legacy dislike remains in the opinion score, not the effective political/combat relation.

**Required real-NeoForge tests (do not claim passed before artifacts and assertions):**

1. [30-cycle baseline sibling scenario](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42409362191): two historical enemies with `-90` relations declare war *before* becoming two subjects of Khazrad. Assert one real `FEUDAL_INTERNAL_PEACE` event, no subsequent war declaration/defensive call, no treasury corruption or bad persisted feudal graph. Pinned source: `de28d96...`.
2. [30-cycle full-bloc test](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42409549600): same scenario on `60d103...`, with additional explicit owner-specific negative checks for embargoes, isolation, tariffs, unilateral trade terminations, reconnaissance, proxy-war payments, and attempts to attack the fellow subject.
3. [65-cycle existing reciprocal protection regression](https://github.com/bradleybogdan-rgb/Realmforge/actions/runs/42409619205): requires at least one successful lawful liege-to-subject protection declaration and one subject-to-liege protection declaration on `60d103...`; zero relationship graph and transfer errors. Preserves the already-verified externally defensive obligations while forbidding internal wars.

**Interpretation and outstanding design choice:** Sibling peace, trade and non-hostility are automatic; **a sibling's direct military deployment to defend another sibling** is still mediated by the overlord and ordinary lawful alliance/military systems, rather than automatically mass-declaring wars. Consider whether explicit mutual defensive participation (with lawful truce and force constraints) is desired in a later focused feature; do not silently grant free companies. A kingdom becoming independent loses the automatic bloc relationship immediately, without erasing its saved historic opinion or granting a gratuitous hostile war.

**Validation limit:** NPC headless server tests cannot by themselves verify player/client-facing map captions, renderer details or HYW mod behavior in a fully configured client; separately verify those before merging.

## Remaining issues, staged for gated integration

1. **Final-capital concurrency:** The previous 120-cycle two-besieger run observed one legal submission per defeated subject but did NOT force same-tick completion by competing captors. Build a deterministic CI-only collision fixture against the real siege resolution, assert one active liege, intact original capital, no double tribute, and unchanged saved UUID graph. Avoid adding new live-game commands or minting resources to force outcomes.
2. **Sustainable economic recovery:** Eight artificial kingdoms with 32 bare holdings each hit zero treasury by cycle 42 and remained at zero through 160 cycles; in a productive 12-hold zero-cash control all eight recovered to positive balances by cycle 80. The first case is structural negative surplus, not a universal ledger bug. Audit already-existing `EconomicRecoveryPolicy` and `InfrastructureAdaptationMath` and establish a safe, non-minting response to sustained administrative deficits (e.g., realistic expense reduction or territorial consolidation). Test naturally developed kingdoms and smaller rescue fixtures before changing fiscal algorithms.
3. **Military scaling:** Matched real 60-cycle trials with 16 vs 24 initially recruited companies spent 417.26s vs 527.47s wall time; server-thread measured 113.59s vs 230.53s; virtual movement 63.48s vs 148.19s; strategic orders 26.75s vs 57.65s, assist/withdrawal 11.72s vs 28.24s. Additional recruitment differed (167 vs 237 mobilizations), so do not equate this with pure big-O company scaling. First profile/index redundant threat and assistance scans; only commit behavior-preserving, measured changes.
4. **Regression gates:** Pinned exact gameplay SHA and deterministic test setup, source build, disposable NeoForge 1.21.1 world, event-level and persisted-snapshot feudal integrity, transfer/treasury conservation, no liege war, treaty enforcement, protection defense, capitals and capture, outcome scorecards, runtime exceptions, and representative 50-150+ cycle economic and military scenarios. Also validate relevant player-facing actions on client before release candidate.

## Merge criteria

Do not merge until the whole integration branch builds, matched tests show no regressions against K3 behaviour and the existing stacked draft PRs, all test failures are explained or fixed, and source/jar identities are pinned to real builds. Any outstanding feature gaps must be consciously resolved or explicitly excluded. Prepare a reviewable integration PR and a concise change-by-change rollout summary; **do not alter `main` without a subsequent explicit final merge decision.**
