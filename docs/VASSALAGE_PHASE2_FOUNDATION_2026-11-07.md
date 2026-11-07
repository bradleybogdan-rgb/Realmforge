# Realmforge Stage 2 — Vassalage foundation

**Source branch:** `development/realmforge-vassalage-phase2-foundation` (forked from experimental Stage 1 Annex/Sack/Raze). **K3 `main` is untouched.**

This is the first tested development increment of the vassalage phase. It is **not** a complete system of loyalty, independence, tribute negotiation, or player UI.

## Feudal victory is distinct from land annexation

- Normal noncapital holdings continue to offer the three existing choices: **ANNEX / SACK / RAZE**.
- An NPC capital **cannot** be targeted while the owner holds any other real NPC territory.
- If the target kingdom retains **only its capital**, a legitimate ongoing war may target that capital, provided the attacking kingdom is independent and the defender is not already a subject.
- Successful siege of the final capital has **one resolution: VASSALIZE**. The original saved claim and holding stay with the defeated kingdom. The defeated kingdom survives with its original UUID, name, culture, treasury, surviving regiments, custom soldier equipment, AI, and economic systems.
- The new liege is stored as a persistent UUID relationship, not an alias or ownership substitution. The defeated capital's garrison has genuinely been defeated; no free replacement troops appear.
- If a defeated one-hold kingdom already had direct subjects, their obligations are succeeded by the winning kingdom, preserving a flat **one-tier** vassal hierarchy. No subordinate kingdom becomes a nested overlord.

## Economic and political responsibilities

- Real tribute once each NPC economic cycle: initial rate **15% of a subject's positive recurring surplus**, not of inventory and not a fabricated tax base.
- The transfer is bounded by the subject's **real available treasury after a safety reserve**, and the liege's 1,000,000-emerald ceiling. Paid balances are debited and credited identically. Negative-profit or insolvent realms pay **nothing**.
- Each actual payment and unpaid due is traceable through `VASSAL_TRIBUTE_SETTLEMENT` and `VASSAL_TRIBUTE_DEBIT/CREDIT`. Unpaid portions are diagnostics, not phantom debt minted into a balance.
- The defeated kingdom's foreign wars are ended on submission to stop immediate automatic reconquest/retaliation loops; ordinary peacetime recovery and independent economic operation continue.
- A subject cannot initiate independent offensive wars through the normal NPC campaign declaration gate, nor declare a normal war on its own liege. Independence wars are a **later** explicit mechanic.
- **Protection:** An overlord can enter an external war to defend a subject, using existing diplomatic declaration rules without bypassing truces or fabricating regiments. Actual companies and military expenses still flow through existing AI.
- If a saved liege UUID cannot be resolved, the realm is made independent rather than permanently trapped.

## Known exclusions — do not claim completion

- No dynamic loyalty/obedience/rebellion, negotiated concessions, player overlord/user interface, dynamic tribute rates, or vassal military summons/transfers yet.
- Player kingdom treasury parity and native post-siege choice UI are not certified. Minecraft's older player-claim level `liege` mechanic is distinct from the new **kingdom-to-kingdom** feudal hierarchy; they must not be falsely identified as equivalent.
- Stage 1 player annex/sack/raze transaction parity is still pending on that experimental branch. The user's explicit request advances NPC Stage 2 now without merging an unfinished baseline.
- Real Minecraft tests must check capital siege gates **and** actual feudal outcomes. Passing Gradle audits alone does not certify physical siege, saved claimant, player UI or runtime economies.

## Validation plan

1. Unit audit (Gradle `auditVassalagePolicy`): final-capital eligibility, no nested hierarchy, strict positive-surplus transfer, treasury reserve/ceiling.
2. Existing Gradle `check` must pass; zero conquest regression failures.
3. Real 130-cycle test fixture `vassalage_last_capital.json`: two neighbouring independent realms, only capitals, explicit war, real victorious field regiments, productive defender capital. Demand at least one successful `VASSALIZATION_APPLIED` event and subsequent `VASSAL_TRIBUTE_SETTLEMENT` traces, with unchanged NPC claim owner and conserved treasury.
4. Real 65-cycle control `vassalage_capital_protected.json`: defender owns a second claim; no capital vassalization while the second remains. A later final-capital event is legal if the second is conquered.
5. Longer sandbox scenarios for subject insolvency, succession of subjects, defensive assistance and non-repeating submission.
6. Only once the foundation is validated, move to loyalty, rebellion, feudal requests, and player interaction.

**Acceptance rule:** simulated kingdom success/failure and distribution are not forced. We require correctness, economic conservation, sustained decision-making, plausible treaties, no holding/roster duplication, and no permanent dead-ends.
