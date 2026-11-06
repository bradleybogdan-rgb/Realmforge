package com.bannerclaim;

import java.lang.reflect.Method;

/** Run in the mod's developer classpath to regression-check key AI invariants. */
public final class NpcAiConsistencyAudit {
    private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    private static Object invoke(String name,Class<?>[] arguments,Object... values) throws Exception {
        Method method=NpcKingdomManager.class.getDeclaredMethod(name,arguments);
        method.setAccessible(true);
        return method.invoke(null,values);
    }
    public static void main(String[] args) throws Exception {
        var kingdom=new NpcKingdomManager.Kingdom("Alpha");
        var fort=new NpcKingdomManager.Territory("Alpha Hold","minecraft:overworld",0,0);
        fort.claimed=true;fort.garrisonSoldiers=10;
        kingdom.territories.add(fort);
        var friendlyMethod=new Class<?>[]{NpcKingdomManager.Kingdom.class,
            NpcKingdomManager.Territory.class,long.class};
        check((int)invoke("friendlyStrengthNear",friendlyMethod,kingdom,fort,192L*192L)==10,
            "The holding's garrison must be counted exactly once");
        var company=new NpcKingdomManager.NpcPatrol("alpha-1",fort,0,"INFANTRY");
        company.strength=7;kingdom.patrols.add(company);
        check((int)invoke("friendlyStrengthNear",friendlyMethod,kingdom,fort,192L*192L)==17,
            "Nearby friendly company should add seven to ten garrison defenders");
        company.x=1000;
        check((int)invoke("friendlyStrengthNear",friendlyMethod,kingdom,fort,192L*192L)==10,
            "Distant troops must not count as immediately protecting the holding");

        var state=new NpcKingdomManager.State();
        var rival=new NpcKingdomManager.Kingdom("Beta");
        var beta=new NpcKingdomManager.Territory("Beta Hold","minecraft:overworld",800,0);
        beta.claimed=true;rival.territories.add(beta);
        var otherDimension=new NpcKingdomManager.Kingdom("Gamma");
        var distant=new NpcKingdomManager.Territory("Gamma Hold","minecraft:the_nether",0,0);
        distant.claimed=true;otherDimension.territories.add(distant);
        state.kingdoms.put("alpha",kingdom);state.kingdoms.put("beta",rival);
        state.kingdoms.put("gamma",otherDimension);
        Class<?>[] pairTypes={NpcKingdomManager.State.class,NpcKingdomManager.Kingdom.class,
            NpcKingdomManager.Kingdom.class};
        long first=(long)invoke("geopoliticalPairDistanceSq",pairTypes,state,kingdom,rival);
        check(first==800L*800L,"Cached holding distance is incorrect");
        check((long)invoke("geopoliticalPairDistanceSq",pairTypes,state,kingdom,otherDimension)==Long.MAX_VALUE,
            "Cross-dimensional holdings cannot create a physical border");
        beta.x=1200;
        invoke("invalidateGeopoliticalGeometry",new Class<?>[]{});
        check((long)invoke("geopoliticalPairDistanceSq",pairTypes,state,kingdom,rival)==1200L*1200L,
            "Territorial changes must invalidate the positional cache");

        Class<?>[] gate={boolean.class,boolean.class,boolean.class,boolean.class,boolean.class,boolean.class};
        check((boolean)invoke("campaignLaunchPermitted",gate,true,true,true,true,true,true),
            "Viable campaigns must remain permitted");
        for(int veto=0;veto<6;veto++){
            Object[] flags={true,true,true,true,true,true};flags[veto]=false;
            check(!(boolean)invoke("campaignLaunchPermitted",gate,flags),
                "Campaign gate ignored constraint "+veto);
        }
        System.out.println("PASS: defender counts, cached relative geometry and invalidation, unified campaign feasibility");
    }
}
