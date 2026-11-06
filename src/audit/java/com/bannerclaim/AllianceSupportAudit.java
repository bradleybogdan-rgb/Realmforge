package com.bannerclaim;

/** Pure Java 21 tests: the AI must never fabricate help or make it automatic. */
public final class AllianceSupportAudit {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        check(!AllianceSupportMath.trusted(50,false),"ordinary friendly contacts aren't automatic donors");
        check(AllianceSupportMath.trusted(80,false),"strong diplomacy opens voluntary assistance");
        check(AllianceSupportMath.trusted(45,true),"defensive allies may assist one another");
        check(AllianceSupportMath.grant(5000,2200,400,1200)==280,"grant must draw only 10% of free donor funds");
        check(AllianceSupportMath.grant(1000,700,100,1000)==0,"poor donor cannot give money");
        check(AllianceSupportMath.grant(25000,3000,2000,1500)==0,"no grants to adequately funded partners");
        check(AllianceSupportMath.canGiftCompany(10,5,1,3,2000,600,true,true,true),"actual surplus may be gifted");
        check(!AllianceSupportMath.canGiftCompany(6,5,1,3,2000,600,true,true,true),"needed defenders cannot be gifted");
        check(!AllianceSupportMath.canGiftCompany(10,5,1,3,2000,600,false,true,true),"committed/deployed company not transferable");
        check(!AllianceSupportMath.canGiftCompany(10,5,3,3,2000,600,true,true,true),"no capacity means no gift");
        check(!AllianceSupportMath.canGiftHolding(12,1,90,true,true,true,false,true),"cannot give land while defending a war");
        check(!AllianceSupportMath.canGiftHolding(12,1,90,true,false,false,false,true),"land cannot be gifted without shared strategic risk");
        check(!AllianceSupportMath.canGiftHolding(12,1,90,true,true,false,false,false),"contested or distant holding cannot be gifted");
        check(AllianceSupportMath.canGiftHolding(12,1,90,true,true,false,false,true),"very strong coalition can cede a safe peripheral holding");
        System.out.println("Alliance support audit passed: trust, donor reserves, exact grants, real surplus companies, land safety and strategic conditions");
    }
}
