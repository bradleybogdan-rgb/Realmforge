package com.bannerclaim;

public final class ConsolidationBootstrapAudit {
    private static int count;
    private static void check(boolean yes, String what) {
        count++;if(!yes)throw new AssertionError(what);
    }
    public static void main(String[] args) {
        check(KingdomBootstrapPolicy.canDevelopVirtualHolding(true,true,false),
            "Registered distant capital develops without loading its tower");
        check(KingdomBootstrapPolicy.canDevelopVirtualHolding(true,false,false),
            "Placed tower develops normally");
        check(!KingdomBootstrapPolicy.canDevelopVirtualHolding(false,true,false),
            "Unclaimed construction site cannot produce free income");
        check(!KingdomBootstrapPolicy.canDevelopVirtualHolding(true,false,true),
            "Holding under siege does not freely restructure");
        check(!KingdomBootstrapPolicy.canSpawnPhysicalHoldingUnits(true,true),
            "Distant pending tower does not create physical guards");
        check(KingdomBootstrapPolicy.canSpawnPhysicalHoldingUnits(true,false),
            "Completed nearby garrison can spawn");
        check(!KingdomBootstrapPolicy.canRecruitInPeace(0,0,10,350,120),
            "Zero-income bootstrap cannot buy an unsustainable army");
        check(!KingdomBootstrapPolicy.canRecruitInPeace(5,4,12,400,120),
            "Starter economy should not fund large unsustainable army");
        check(KingdomBootstrapPolicy.canRecruitInPeace(40,23,30,120,120),
            "Profitable ordinary army is viable");
        check(KingdomBootstrapPolicy.canRecruitInPeace(15,12,20,400,120),
            "Rich growing realm may finance bounded peacetime temporary deficit");
        check(!KingdomBootstrapPolicy.canRecruitInPeace(15,12,20,340,120),
            "Deficit can't consume starter farm and twelve-cycle runway");
        check(!KingdomBootstrapPolicy.canRecruitInPeace(15,12,20,110,120),
            "Can't spend normal reserve");
        System.out.println("Consolidated bootstrap audit passed: "+count+" assertions");
    }
}
