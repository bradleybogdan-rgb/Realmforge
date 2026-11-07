package com.bannerclaim;

import java.util.*;
import java.lang.reflect.*;
import net.minecraft.nbt.*;

/** Regression checks for the optional, single, persistent edict economy.
 * This audit must test current rules rather than the removed prepaid multi-edict design.
 */
public final class NpcEdictAudit {
    static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static NpcEdicts.Facts facts(int fatigue,int military,int remote,int missing,int threat,int surplus,
                                 int siege,int development,int trade,int opportunity,int horizon){
        return new NpcEdicts.Facts(50,10000,military,fatigue,remote,remote,missing,threat,surplus,
            siege,development,trade,opportunity,horizon,0,120,0,1);
    }
    static Object call(String method,Class<?>[] types,Object...args)throws Exception{
        Method m=NpcKingdomManager.class.getDeclaredMethod(method,types);m.setAccessible(true);return m.invoke(null,args);
    }
    public static void main(String[] args)throws Exception{
        optionalSinglePolicy();persistenceAndEconomy();reviewClock();
        System.out.println("NPC edict audit passed: optional single policy, need-based selection, reserves, persistent saves, recurring upkeep and nonexclusive campaigns.");
    }
    static void reviewClock(){
        require(!NpcEdicts.reviewDue(36000,36000),"Duplicate strategic cycle reviewed");
        require(!NpcEdicts.reviewDue(71999,36000),"Policy reviewed before cycle elapsed");
        require(NpcEdicts.reviewDue(72000,36000),"Policy review missed its cycle");
        require(!NpcEdicts.reviewDue(0,36000),"Clock rollback advanced review");
    }
    static void optionalSinglePolicy(){
        var empty=facts(0,0,0,0,0,0,0,0,0,0,0);
        require(NpcEdicts.choose(empty,Set.of())==null,"Kingdom purchased an unnecessary edict");
        var campaign=facts(40,20,0,0,0,0,0,0,0,1000,3);
        require(NpcEdicts.choose(campaign,Set.of())==NpcEdicts.Policy.DECISIVE_CAMPAIGN,
            "Attractive offensive was not funded");
        var fatigue=facts(100,0,0,0,20,0,0,0,0,0,0);
        require(NpcEdicts.choose(fatigue,Set.of())==NpcEdicts.Policy.VETERANS_RELIEF,
            "Sustained war-fatigue relief for a threatened kingdom was not considered");
        require(NpcEdicts.value(NpcEdicts.Policy.VETERANS_RELIEF,fatigue,true)>
                NpcEdicts.value(NpcEdicts.Policy.VETERANS_RELIEF,fatigue,false),
            "Existing relief policy incorrectly pays a second enactment fee");
        require(NpcEdicts.choose(facts(0,0,40,0,0,0,0,0,0,0,0),Set.of(),
            EnumSet.of(NpcEdicts.Policy.EMERGENCY_REINFORCEMENT))==NpcEdicts.Policy.EMERGENCY_REINFORCEMENT,
            "High-demand remote-reinforcement policy was ignored");
        require(NpcEdicts.choose(empty,Set.of(),Set.of())==null,"Ineligible edict purchased");
        var poor=new NpcEdicts.Facts(50,120,0,0,20,20,0,0,0,0,0,0,0,0,0,120,0,1);
        require(NpcEdicts.choose(poor,Set.of())==null,"Policy spent protected cash reserves");
        require(NpcEdicts.choose(campaign,Set.of(NpcEdicts.Policy.VETERANS_RELIEF))==null,
            "Kingdom enacted a second policy while one was active");
        require(NpcEdicts.Policy.VETERANS_RELIEF.price(50,0)==325,
            "Relief price must include the updated minimum enactment and one-cycle upkeep");
        require(NpcEdicts.Policy.SUPPLY_CONTRACTS.price(50,20)==316,
            "Supply contract price must include activation plus 80% of military upkeep");
        require(NpcEdicts.value(NpcEdicts.Policy.DECISIVE_CAMPAIGN,campaign,true)>
                NpcEdicts.value(NpcEdicts.Policy.DECISIVE_CAMPAIGN,campaign,false),
            "Keeping current edict charged its activation fee again");
    }
    static void persistenceAndEconomy()throws Exception{
        var k=new NpcKingdomManager.Kingdom("Test");
        var t=new NpcKingdomManager.Territory("Home","minecraft:overworld",0,0);t.claimed=true;
        k.territories.add(t);k.territories.add(new NpcKingdomManager.Territory("Rear","minecraft:overworld",100,0));
        var p=new NpcKingdomManager.NpcPatrol("p",t,0,"INFANTRY");k.patrols.add(p);
        Class<?>[] type={NpcKingdomManager.Kingdom.class};
        int gross=(Integer)call("grossUpkeep",type,k),military=(Integer)call("militaryUpkeep",type,k);
        require(gross>military,"Administrative overhead was not separated");
        var c=new NpcKingdomManager.EdictCommitment();c.remaining=Integer.MAX_VALUE;
        c.coverage=100;c.target="objective";
        k.edicts.put(NpcEdicts.Policy.SUPPLY_CONTRACTS,c);k.edictReviewTick=12345;
        require((Integer)call("upkeep",type,k)==gross-military,
            "Supply coverage double charged military upkeep");
        var reload=NpcKingdomManager.Kingdom.load(k.save());
        var saved=reload.edicts.get(NpcEdicts.Policy.SUPPLY_CONTRACTS);
        require(saved!=null&&saved.remaining==Integer.MAX_VALUE&&saved.coverage==100&&
            saved.target.equals("objective")&&reload.edictReviewTick==12345,
            "Persistent edict or review tick changed on reload");
        c.remaining=0;require((Integer)call("upkeep",type,k)==gross,
            "Inactive supply policy still reduced upkeep");
        k.edicts.clear();k.warWeariness=40;
        c.remaining=Integer.MAX_VALUE;c.benefit=true;
        k.edicts.put(NpcEdicts.Policy.MARTIAL_LAW,c);
        double loss=(Double)call("scaledLoss",new Class<?>[]{NpcKingdomManager.Kingdom.class,double.class},k,10.0);
        k.edicts.clear();double normal=(Double)call("scaledLoss",new Class<?>[]{NpcKingdomManager.Kingdom.class,double.class},k,10.0);
        require(Math.abs(loss-normal*.75)<.00001,"Martial Law loss reduction incorrect");
        c.target="Other:objective";k.edicts.put(NpcEdicts.Policy.DECISIVE_CAMPAIGN,c);
        var enemy=new NpcKingdomManager.Kingdom("Other");
        var enemyCapital=new NpcKingdomManager.Territory("Enemy capital",t.dimension,200,0);
        enemyCapital.claimed=true;
        var objective=new NpcKingdomManager.Territory("Objective",t.dimension,400,0);
        objective.claimed=true;
        var unrelated=new NpcKingdomManager.Territory("Other site",t.dimension,600,0);
        unrelated.claimed=true;
        enemy.territories.add(enemyCapital);
        enemy.territories.add(objective);
        enemy.territories.add(unrelated);
        Class<?>[] targetTypes={NpcKingdomManager.Kingdom.class,NpcKingdomManager.Kingdom.class,NpcKingdomManager.Territory.class};
        require((Boolean)call("permittedObjective",targetTypes,k,enemy,objective),
            "Funded legitimate enemy objective not permitted");
        require((Boolean)call("permittedObjective",targetTypes,k,enemy,unrelated),
            "Decisive Campaign improperly blocks independent military objectives");
        require(!(Boolean)call("permittedObjective",targetTypes,k,enemy,t),
            "Attacker-owned holding was treated as a legitimate enemy objective");
        require(!(Boolean)call("permittedObjective",targetTypes,k,enemy,enemyCapital),
            "Enemy capital permitted while another enemy holding survives");
        enemy.territories.remove(unrelated);
        enemy.territories.remove(objective);
        require((Boolean)call("permittedObjective",targetTypes,k,enemy,enemyCapital),
            "Independent last capital should be a lawful submission objective");
        enemy.overlordId=UUID.randomUUID().toString();
        require(!(Boolean)call("permittedObjective",targetTypes,k,enemy,enemyCapital),
            "Protected subject capital was treated as an independent conquest objective");
        k.edicts.clear();c.benefit=true;c.partner="alpha|beta";
        k.edicts.put(NpcEdicts.Policy.MERCHANT_COMPACT,c);
        require((Boolean)call("compactPartner",new Class<?>[]{NpcKingdomManager.Kingdom.class,String.class},k,"ALPHA"),
            "Partner identity mismatch");
        require(!(Boolean)call("compactPartner",new Class<?>[]{NpcKingdomManager.Kingdom.class,String.class},k,"gamma"),
            "Compact protected unrelated kingdom");
        CompoundTag legacy=k.save();legacy.remove("edicts");legacy.remove("edictReviewTick");
        require(NpcKingdomManager.Kingdom.load(legacy).edicts.isEmpty(),"Legacy save gained an edict");
        // Previous worlds with multiple policies migrate to a single active policy.
        var multiple=k.save();ListTag list=new ListTag();
        list.add(c.save(NpcEdicts.Policy.MERCHANT_COMPACT));
        list.add(c.save(NpcEdicts.Policy.MARTIAL_LAW));multiple.put("edicts",list);
        require(NpcKingdomManager.Kingdom.load(multiple).edicts.size()==1,
            "Legacy world retained multiple simultaneous edicts");
    }
}
