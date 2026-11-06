package com.bannerclaim;

/** Deterministic economic safety and lifecycle rules. No Minecraft world needed. */
public final class RealmforgeStabilizationAudit {
    private static int checks;
    private static void verify(boolean condition,String description){
        checks++;
        if(!condition)throw new AssertionError(description);
    }
    public static void main(String[] args){
        var farm=new HoldingInfrastructure.Building(HoldingInfrastructure.Category.FARMS,1,"");
        var market=new HoldingInfrastructure.Building(HoldingInfrastructure.Category.MARKET,1,"");
        var barracks=new HoldingInfrastructure.Building(HoldingInfrastructure.Category.BARRACKS,1,"");
        verify(HoldingInfrastructure.effect(farm,"income")-HoldingInfrastructure.maintenance(farm)>=6,
            "Basic farm must have useful payback within 34 cycles");
        verify(HoldingInfrastructure.effect(market,"income")-HoldingInfrastructure.maintenance(market)>=6,
            "Basic market must have useful payback within 34 cycles");
        verify(HoldingInfrastructure.maintenance(barracks)==4,"Nonproductive barracks keeps real upkeep");
        verify(!KingdomBudgetPolicy.invest(false,0,-4,500,200,120),
            "Cannot buy a barracks as the first peaceful investment");
        verify(KingdomBudgetPolicy.invest(false,0,6,500,200,120),
            "First productive farm allowed with reserve");
        verify(!KingdomBudgetPolicy.invest(false,6,-4,500,200,120),
            "One farm cannot support a speculative barracks");
        verify(!KingdomBudgetPolicy.invest(false,12,-4,500,200,120),
            "Productive-building reserve protects the 200-emerald next investment");
        verify(KingdomBudgetPolicy.invest(false,12,-4,700,200,120),
            "Healthy financed peacetime barracks remains possible");
        verify(!KingdomBudgetPolicy.replace(false,8,-6,600,200,100),
            "Cannot replace a trading market with unproductive intelligence");
        verify(KingdomBudgetPolicy.replace(false,8,6,600,200,100),
            "Useful positive-net replacement remains possible");
        verify(KingdomBudgetPolicy.replace(true,8,-6,600,200,100),
            "Funded wartime defense retains a real emergency exception");
        verify(InfrastructureAdaptationMath.shouldEmergencyDemolish(4,4,1),
            "Tier I austerity can end a recurring deficit");
        verify(!InfrastructureAdaptationMath.shouldEmergencyDemolish(-6,20,1),
            "Never demolish productive tier I to fix the budget");
        verify(!InfrastructureAdaptationMath.shouldEmergencyDemolish(0,0,1),
            "Never demolish buildings in a balanced portfolio");
        verify(!KingdomBudgetPolicy.rebuildAllowed(5*36000,0,"BARRACKS","BARRACKS"),
            "Austerity demolition cannot be immediately reversed");
        verify(KingdomBudgetPolicy.rebuildAllowed(21*36000,0,"BARRACKS","BARRACKS"),
            "Reinvestment is possible after sustained recovery");
        verify(KingdomBudgetPolicy.rebuildAllowed(5*36000,0,"BARRACKS","FARMS"),
            "Demolished barracks may become an economic farm");
        verify(!KingdomBudgetPolicy.garrisonRehire(5*36000,0,15,1000,150,false),
            "Five-cycle Khazrad rehire loop prevented");
        verify(KingdomBudgetPolicy.garrisonRehire(12*36000,0,15,1000,150,false),
            "Healthy twelve-cycle garrison recovery is allowed");
        verify(!KingdomBudgetPolicy.garrisonRehire(12*36000,0,2,1000,150,false),
            "Revenue too weak to support peacetime guards");
        verify(KingdomBudgetPolicy.garrisonRehire(5*36000,0,0,1000,150,true),
            "Real imminent siege overrides peacetime spending delay");
        verify(!KingdomBudgetPolicy.territorialGrievance(0,0,-4,0,true),
            "Bankruptcy alone does not cause a territorial grievance");
        verify(!KingdomBudgetPolicy.territorialGrievance(4,0,-4,0,true),
            "A realm with no army cannot automatically radicalize diplomacy");
        verify(!KingdomBudgetPolicy.territorialGrievance(4,3,10,500,false),
            "A border without a real rival is not a grievance");
        verify(KingdomBudgetPolicy.territorialGrievance(4,3,10,500,true),
            "Funded military frontier contention can still cause friction");
        verify(ProductiveFrontierMath.stagedJustified(800,120,300,12,20,15,142,240),
            "A funded frontier can be founded before both tier II businesses are prepaid");
        verify(!ProductiveFrontierMath.stagedJustified(300,120,300,12,20,15,142,240),
            "Staged frontier still pays real initial costs and upkeep runway");
        verify(!ProductiveFrontierMath.stagedJustified(800,120,300,12,5,15,142,240),
            "Unfunded immediate operating deficit blocks founding");
        verify(!ProductiveFrontierMath.stagedJustified(800,120,300,12,20,-2,142,240),
            "Long-run unprofitable frontier blocked");
        verify(!ProductiveFrontierMath.stagedJustified(800,120,300,12,20,15,270,240),
            "Staged founding does not ignore complete-project payback");
        // Simulate isolated 120-cycle bootstrap with the actual base Tier-I
        // effects, construction price and per-cycle costs. This is NOT a world sim.
        int purse=500,flow=0;
        for(int cycle=0;cycle<120;cycle++){
            if(cycle==0){verify(KingdomBudgetPolicy.invest(false,flow,6,purse,200,120),"Farm is affordable");
                purse-=200;flow+=HoldingInfrastructure.effect(farm,"income")-HoldingInfrastructure.maintenance(farm);}
            if(cycle==24&&purse>=320){purse-=200;flow+=HoldingInfrastructure.effect(market,"income")-HoldingInfrastructure.maintenance(market);}
            purse+=flow;
            verify(purse>=0,"Productive-only bootstrap never bankrupts at cycle "+cycle);
        }
        verify(flow>=12&&purse>500,"Bootstrap funds a positive-net portfolio and saves real money");
        System.out.println("Realmforge stabilization audit passed: "+checks+" deterministic checks");
    }
}
