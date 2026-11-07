package com.bannerclaim;

/** Isolated no-world audit of replacement opportunity costs and no-refund policy. */
public final class InfrastructureAdaptationAudit {
    private static void ok(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    public static void main(String[] ignored){
        var hold=new HoldingInfrastructure.Site();
        hold.apply(3,HoldingInfrastructure.Category.BARRACKS,"build","");
        hold.apply(3,HoldingInfrastructure.Category.WORKSHOP,"build","");
        hold.apply(3,HoldingInfrastructure.Category.INTELLIGENCE,"build","");
        ok(hold.remainingSlots(3)==0,"Full site reproduces the development deadlock");
        ok(!hold.rejection(3,HoldingInfrastructure.Category.FARMS,"build","").isEmpty(),
            "Income improvement is blocked before redevelopment");
        int previousMaintenance=hold.maintenance();
        hold.apply(3,HoldingInfrastructure.Category.WORKSHOP,"demolish","");
        hold.apply(3,HoldingInfrastructure.Category.FARMS,"build","");
        ok(hold.remainingSlots(3)==0&&hold.get(HoldingInfrastructure.Category.WORKSHOP)==null
            &&hold.get(HoldingInfrastructure.Category.FARMS)!=null,"Paid swap uses same three slots");
        ok(hold.maintenance()==previousMaintenance,"Maintenance is accounted for, never duplicated");
        ok(hold.effect("income")==10,"Productive income appears only after replacement");
        double recovery=InfrastructureAdaptationMath.replacementScore(0,5,750,0,0,0,0,0,false,200);
        ok(recovery>-2,"A financially stagnant kingdom can value a productive replacement");
        double reversal=InfrastructureAdaptationMath.replacementScore(0,-5,-750,0,0,0,0,0,false,200);
        ok(reversal<recovery&&reversal<0,"No pointless immediate reversal");
        var charter=new HoldingInfrastructure.Site();
        charter.apply(3,HoldingInfrastructure.Category.FARMS,"build","");
        charter.apply(3,HoldingInfrastructure.Category.FARMS,"specialize","exports");
        int exportIncome=charter.effect("income");
        charter.apply(3,HoldingInfrastructure.Category.FARMS,"demolish","");
        charter.apply(3,HoldingInfrastructure.Category.FARMS,"build","");
        charter.apply(3,HoldingInfrastructure.Category.FARMS,"specialize","tenants");
        ok(charter.effect("income")>exportIncome&&charter.level(HoldingInfrastructure.Category.FARMS)==2,
            "Rechartering pays for both build and specialization and changes real revenue");
        ok(InfrastructureAdaptationMath.shouldEmergencyDemolish(30,22,3),"Loss-making tier III eligible for austerity");
        ok(InfrastructureAdaptationMath.shouldEmergencyDemolish(4,22,1),"Loss-making tier I may be dismantled in a real deficit");
        ok(!InfrastructureAdaptationMath.shouldEmergencyDemolish(-6,22,1),"Profitable tier I is protected");
        System.out.println("PASS: infrastructure redevelopment, slot freeing, income conservation, no churn and emergency triage");
    }
}
