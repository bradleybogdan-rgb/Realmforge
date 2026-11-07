package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * No random outcome quotas. Each conquered non-capital has actual alternatives,
 * ranked from real economic and operational circumstances. This dependency-free
 * policy is shared by the production siege resolver and its regression audit.
 */
public final class ConquestOutcomePolicy {
    private ConquestOutcomePolicy() {}
    public enum Outcome { ANNEX, SACK, RAZE, LIBERATE }
    public static final long SACK_RECOVERY_TICKS = 6L * 36000L;

    public record Facts(int annexNetPerCycle, int ownNetPerCycle, int ownTreasury,
                        int defenderTreasury, int localIncome, int buildingInvestment,
                        int nearestFriendlyBlocks, int defenderNearbySoldiers,
                        int victoriousSoldiers, int ownFieldSoldiers, int defenderFieldSoldiers,
                        int availableSackLoot, boolean occupiedAncestralHome,
                        boolean eligibleOriginalFounder, int personalityRisk,
                        int personalityOpportunity, int personalityReclaim,
                        boolean razeClaimPermitted, int improvedFrontierTargets) {}

    public record Ranked(Outcome outcome, int value, String why) {}

    static int cap(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    /** No conjured reward. This is an estimate of real national treasury that
     * can be extracted from a particular occupied site after its garrison falls. */
    public static int sackLoot(int currentTreasury, int siteIncome, int buildings,
                               int lootPercentModifier) {
        int funds = Math.max(0, currentTreasury);
        // Treasury extraction requires actual local production to plunder. The
        // first two real Minecraft runs found 14 and 34 raids against the SAME
        // depleted hold: global treasury was paying for an empty site every
        // six cycles. Do not recreate that economic exploit.
        if (funds == 0 || siteIncome <= 0) return 0;
        int perSiteCap = cap(Math.max(0, siteIncome) * 5
            + Math.max(0, buildings) * 40, 0, 420);
        int share = Math.max(0, funds / 4);
        int yield = Math.max(0, perSiteCap * cap(100 + lootPercentModifier, 25, 200) / 100);
        return Math.min(funds, Math.min(share, yield));
    }

    /** A raid must never leave a larger physical claim than its remaining fort
     * tier permits. Such a fort cannot be downgraded by sacking alone. */
    public static boolean fortDamageKeepsClaimValid(int sizeChunks, int currentFortTier) {
        if(currentFortTier<=0)return false;
        int reducedTier=currentFortTier-1;
        return sizeChunks<=3+3*reducedTier;
    }

    public static boolean sackCooldownActive(long now, long lastSackAt) {
        return lastSackAt >= 0 && now >= lastSackAt &&
            now - lastSackAt < SACK_RECOVERY_TICKS;
    }

    /**
     * Returns achievable options in score order, not an artificial random
     * distribution. High-risk rulers value positional opportunities differently,
     * but poverty and target vulnerability still have real causal weight.
     */
    public static List<Ranked> rank(Facts f) { return rank(f, true); }

    /** Raid recovery is attached to the HOLD, not the most recent raider.
     * Multiple kingdoms cannot alternate plundering to bypass the cooldown. */
    public static List<Ranked> rank(Facts f, boolean sackAllowed) {
        int distance = Math.max(0, f.nearestFriendlyBlocks());
        boolean isolated = distance >= 2400;
        boolean underfunded = f.ownNetPerCycle() < 0 || f.ownTreasury() < 250;
        boolean rivalStrong = f.defenderFieldSoldiers() > f.ownFieldSoldiers() * 3 / 2;
        int occupationRisk = cap(f.defenderNearbySoldiers() -
            Math.max(0, f.victoriousSoldiers()), 0, 40);
        int economicGain = cap(f.annexNetPerCycle(), -25, 30);
        int postAnnexNet=f.ownNetPerCycle()+f.annexNetPerCycle();
        int runway=postAnnexNet>=0?1000:
            Math.max(0,f.ownTreasury())/Math.max(1,-postAnnexNet);
        int affordable=postAnnexNet>=0?28:runway>=24?18:
            runway>=10?9:runway>=4?0:-25;
        int localProduction=cap(f.localIncome()*5/4,0,35);
        int staging=cap(f.improvedFrontierTargets(),0,3)*12;
        int risk = cap(f.personalityRisk(), -40, 40);
        int opportunism = cap(f.personalityOpportunity(), -40, 40);
        int reclaim = cap(f.personalityReclaim(), -40, 40);

        List<Ranked> out = new ArrayList<>();
        // An exposed forward base is not intrinsically worthless: early
        // conquests are *always* isolated. Value real local production, funded
        // operating runway, and proximity it creates to remaining war targets.
        int annex = 42 + economicGain + affordable + localProduction + staging
            + (f.occupiedAncestralHome() ? 38 + reclaim / 3 : 0)
            + (distance <= 1536 ? 10 : 0) + opportunism / 5
            - occupationRisk - (underfunded ? 13 : 0)
            - (rivalStrong && isolated ? 8 : 0);
        out.add(new Ranked(Outcome.ANNEX, annex,
            "estimated incremental net " + f.annexNetPerCycle() +
            ", post-annex runway " + runway + " cycles, productive income " +
            f.localIncome() + ", improved war target staging " +
            f.improvedFrontierTargets() + ", distance " + distance +
            ", near enemy soldiers " + f.defenderNearbySoldiers()));

        if (sackAllowed && (f.availableSackLoot() > 0 || f.buildingInvestment() > 0)) {
            int sack = 23 + cap(f.availableSackLoot()/8,0,35)
                + cap(f.buildingInvestment()/55,0,22)
                + (underfunded ? 17 : 0) + (isolated ? 10 : 0)
                + opportunism / 4 + (rivalStrong ? 7 : 0)
                - (f.occupiedAncestralHome() ? 40 : 0);
            out.add(new Ranked(Outcome.SACK, sack,
                "transferable treasury " + f.availableSackLoot() +
                ", investment at risk " + f.buildingInvestment()));
        }
        // Even an unproductive hostile outpost has military deployment and
        // territorial value. Razing is available without a compulsory threshold;
        // the AI ranks its actual denial value against annexation and plunder.
        if (f.razeClaimPermitted()) {
            int raze = 10 + cap(f.buildingInvestment()/40,0,45)
                + (rivalStrong ? 25 : 0) + (isolated ? 12 : 0)
                + (f.annexNetPerCycle() < 0 ? 14 : 0)
                + risk / 5 - (f.occupiedAncestralHome() ? 70 : 0);
            out.add(new Ranked(Outcome.RAZE, raze,
                "destroy enemy investment " + f.buildingInvestment() +
                ", opponent field strength " + f.defenderFieldSoldiers()));
        }
        if (f.eligibleOriginalFounder()) {
            int liberate = 65 + (isolated ? 9 : 0)
                + (underfunded ? 6 : 0) + cap(f.buildingInvestment()/80,0,15)
                + reclaim / 4 - Math.max(0, economicGain)*2;
            out.add(new Ranked(Outcome.LIBERATE, liberate,
                "restore eligible original founder without annexation"));
        }
        // Explicit deterministic ties: annex remains safest, no compulsory
        // quotas or forced diversity; the world circumstances select the action.
        out.sort(Comparator.comparingInt(Ranked::value).reversed()
            .thenComparingInt(a -> a.outcome().ordinal()));
        return List.copyOf(out);
    }
}
