package com.bannerclaim;

/** Pure-Java long-horizon anti-deadlock and honest cost policy checks. */
public final class StrategicRecoveryAudit {
    private static int assertions=0;
    private static void check(boolean yes,String why){assertions++;if(!yes)throw new AssertionError(why);}
    public static void main(String[] args){
        int cycles=0;
        for(int n=1;n<=20;n++){
            cycles=EconomicRecoveryPolicy.nextStalledCycles(cycles,true,0,220,230);
            check(cycles==Math.min(n,12),"Break-even counter increments and saturates");
            check(EconomicRecoveryPolicy.recoveryActive(cycles,true,0,220,230)==(n>=12),
                "Recovery activates only after twelve peaceful reviews");
        }
        check(EconomicRecoveryPolicy.nextStalledCycles(12,true,1,220,230)==0,
            "Positive net income ends the deadlock counter");
        check(EconomicRecoveryPolicy.nextStalledCycles(12,false,0,220,230)==0,
            "War or immediate danger resets the counter");
        check(EconomicRecoveryPolicy.nextStalledCycles(12,true,0,500,120)==0,
            "An affordable ordinary project does not trigger austerity");
        check(EconomicRecoveryPolicy.investmentReserve(200,true,1,200,true)==20,
            "Stalled kingdom can pay full 200 with 20 remaining; not a free building");
        check(EconomicRecoveryPolicy.investmentReserve(200,true,0,200,true)==200,
            "Nonproductive building does not consume recovery reserve");
        check(EconomicRecoveryPolicy.investmentReserve(200,false,1,200,true)==200,
            "Ordinary investment reserve remains unchanged");
        check(EconomicRecoveryPolicy.investmentReserve(200,true,40,1850,true)==200,
            "Expensive speculative projects cannot drain the emergency reserve");
        check(EconomicRecoveryPolicy.investmentReserve(200,true,1,200,false)==200,
            "Military projects cannot use the economic recovery exception");
        for(int gross=0;gross<100;gross++){
            int maintenance=TradeRouteEconomics.maintenance(gross);
            check(maintenance>=3&&maintenance<=10,"Maintenance is bounded");
            check(TradeRouteEconomics.net(gross)==Math.max(0,gross-maintenance),
                "Trade gross, overhead and forecast agree");
        }
        check(TradeRouteEconomics.maintenance(5)==3&&TradeRouteEconomics.net(5)==2,
            "Small trade route is modestly profitable");
        check(TradeRouteEconomics.justifiesSetup(5,100,60),"Small route repays setup in fifty cycles");
        check(!TradeRouteEconomics.justifiesSetup(4,100,60),"Weak route fails the sixty-cycle payback");
        check(TradeRouteEconomics.maintenance(30)==10&&TradeRouteEconomics.net(30)==20,
            "Large routes preserve existing ten-emerald overhead and gain");
        check(ProductiveFrontierMath.paybackCycles(1860,14,0)==138,
            "A profitable chartered two-business frontier amortizes the real full price");
        check(ProductiveFrontierMath.justified(2150,120,1860,16,6,14,138,186),
            "A funded, solvent realm may expand for projected commerce");
        check(!ProductiveFrontierMath.justified(1950,120,1860,16,6,14,138,186),
            "The frontier cannot be financed by imaginary future income");
        check(!ProductiveFrontierMath.justified(2150,120,1860,16,-1,14,138,186),
            "Deficit kingdoms cannot speculate their way out of negative upkeep");
        check(!ProductiveFrontierMath.justified(5000,120,1860,16,6,7,271,192),
            "Economically bad expansions fail the payback horizon even if rich");
        check(InfrastructureBalanceProjection.marginalNet(30,30,20,8,20,20,13,100)==-1,
            "Twelve saved admin upkeep must offset the thirteen-emerald upgrade cost");
        check(InfrastructureBalanceProjection.marginalNet(30,35,20,8,20,20,13,100)==4,
            "Administration relief and production are included in the same forecast");
        check(InfrastructureBalanceProjection.effectiveGarrison(20,15)==17,
            "Garrison-upkeep charter changes real effective guard count");
        check(NpcKingdomStability.garrisonPurchaseAllowance(1000,100,50,49,10,false,5)==0,
            "One emerald surplus cannot fund ten-emerald nonemergency recruits");
        check(NpcKingdomStability.garrisonPurchaseAllowance(1000,100,80,50,10,false,5)>0,
            "Healthy surplus retains peaceful garrison recruitment");
        check(NpcKingdomStability.garrisonPurchaseAllowance(1000,100,50,49,10,true,5)>0,
            "Genuine imminent siege still uses its guarded emergency buying path");
        System.out.println("Strategic recovery audit passed: "+assertions+" policy assertions");
    }
}
