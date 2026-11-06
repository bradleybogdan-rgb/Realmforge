package com.bannerclaim;

/** Dependency-free decision/cost regression checks; run with Java 21. */
public final class ForeignPolicyMathAudit {
    private static void check(boolean condition,String reason){if(!condition)throw new AssertionError(reason);}
    public static void main(String[] args){
        var s=new ForeignPolicyMath.Situation(4500,100,4,7,2,3,1,2,2,0,20);
        var military=ForeignPolicyMath.assess(s,"militarist","military_dictatorship","iron_legion",null);
        var merchant=ForeignPolicyMath.assess(s,"mercantile","merchant_republic","free_traders",null);
        var diplomat=ForeignPolicyMath.assess(s,"diplomatic","merchant_republic","diplomats",null);
        check(military.chosen()==ForeignPolicyMath.Focus.MILITARY_PREPARATION,"military identity ignored");
        check(merchant.chosen()==ForeignPolicyMath.Focus.ECONOMIC_DEVELOPMENT||
            merchant.chosen()==ForeignPolicyMath.Focus.DIPLOMATIC_OUTREACH,"merchant identity ignored");
        check(diplomat.chosen()==ForeignPolicyMath.Focus.DIPLOMATIC_OUTREACH,"diplomat identity ignored");
        // The same situation can yield different strategies without referencing visual culture.
        check(military.chosen()!=diplomat.chosen(),"identities collapse into one peacetime strategy");
        var bankrupt=new ForeignPolicyMath.Situation(200,-100,1,3,0,0,0,0,0,0,0);
        check(ForeignPolicyMath.assess(bankrupt,"militarist","military_dictatorship","iron_legion",null)
            .chosen()==ForeignPolicyMath.Focus.ECONOMIC_DEVELOPMENT,"insolvent military kingdom should recover");
        check(ForeignPolicyMath.assess(bankrupt,"treacherous","military_dictatorship","shadow_court",null)
            .chosen()!=ForeignPolicyMath.Focus.FOREIGN_INTRIGUE,"no-purpose intrigue shouldn't win");
        var isolated=new ForeignPolicyMath.Situation(5000,200,2,2,0,0,0,0,0,0,0);
        check(ForeignPolicyMath.assess(isolated,"diplomatic","theocracy","diplomats",null)
            .chosen()!=ForeignPolicyMath.Focus.DIPLOMATIC_OUTREACH,"no one to negotiate with");
        check(ForeignPolicyMath.tariffTransfer(30)==12,"tariff is 40% of actual gross partner payout");
        check(ForeignPolicyMath.tariffTransfer(50)-5>0,"tariff upside must exceed per-cycle upkeep");
        check(ForeignPolicyMath.canFund(500,300,150,30),"affordable policy rejected");
        check(!ForeignPolicyMath.canFund(400,300,150,30),"treasury reserve exceeded");
        System.out.println("PASS: distinct peacetime identities, no cultural stereotype, economic rationality, real tariff arithmetic, reserve limits");
    }
}
