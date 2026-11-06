package com.bannerclaim;

/**
 * Conservative, deterministic gates for actual inter-kingdom assistance.
 * This class owns no money, soldiers or claims: its caller must transfer real
 * saved assets only after checking the Minecraft world and military orders.
 */
final class AllianceSupportMath {
    private AllianceSupportMath() {}
    static final long DONOR_COOLDOWN=24L*36000L;
    static final long RECIPIENT_COOLDOWN=12L*36000L;
    static final long PAIR_COOLDOWN=36L*36000L;
    static final long LAND_COOLDOWN=96L*36000L;

    static boolean trusted(int relations, boolean defensiveAlliance) {
        return relations>=75 || defensiveAlliance&&relations>=40;
    }
    static int grant(int donorTreasury,int protectedReserve,int recipientTreasury,int recipientNeed) {
        int free=Math.max(0,donorTreasury-protectedReserve);
        if(free<2500||recipientTreasury>=recipientNeed)return 0;
        int maximum=Math.min(1200,free/10);
        return Math.max(0,Math.min(maximum,recipientNeed-recipientTreasury));
    }
    static boolean canGiftCompany(int donorCompanies,int donorRequired,int recipientCompanies,
                                  int recipientCap,int recipientTreasury,int recipientReserve,
                                  boolean validCompany,boolean nearbySafeHolding,
                                  boolean recipientNeedsDefense) {
        return recipientNeedsDefense&&validCompany&&nearbySafeHolding&&
            donorCompanies>donorRequired+1&&recipientCompanies<recipientCap&&
            recipientTreasury>=recipientReserve;
    }
    static boolean canGiftHolding(int donorHoldings,int recipientHoldings,int relation,
                                  boolean defensiveAlliance,boolean sharedThreat,
                                  boolean donorAtWar,boolean recipientAtWar,
                                  boolean safePeripheralHolding) {
        return donorHoldings>=10&&recipientHoldings<=2&&relation>=85&&defensiveAlliance&&
            sharedThreat&&!donorAtWar&&!recipientAtWar&&safePeripheralHolding;
    }
}
