package com.bannerclaim;

import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

public final class RegimentHeroesAudit {
    private static void require(boolean condition,String text){if(!condition)throw new AssertionError(text);}
    private static RegimentVeterancy hero(String trait){
        var v=new RegimentVeterancy();v.heroName="Saved Hero";v.heroSlot=3;v.heroTrait=trait;return v;
    }
    public static void main(String[] args)throws Exception{
        var random=RandomSource.create(417);
        RegimentVeterancy v=new RegimentVeterancy();
        v.awardShared(10000,2,random,-1,"feudal_monarchy");
        require(v.level==0&&v.experience==5000,"Two-regiment victory did not grant half a level");
        v=RegimentVeterancy.load(v.save());v.awardShared(10000,2,random,-1,"feudal_monarchy");
        require(v.level==1&&v.experience==0,"Half experience did not survive reload");
        v=new RegimentVeterancy();
        for(int i=0;i<3;i++){v.awardShared(10000,3,random,-1,"theocracy");v=RegimentVeterancy.load(v.save());}
        require(v.level==1&&v.experience==0,"Thirds lost fractional experience");
        AtomicInteger calls=new AtomicInteger();
        RandomSource zero=(RandomSource)Proxy.newProxyInstance(RandomSource.class.getClassLoader(),new Class<?>[]{RandomSource.class},(p,m,a)->{
            if(m.getName().equals("nextInt")){calls.incrementAndGet();return 0;}
            throw new UnsupportedOperationException(m.getName());
        });
        v=new RegimentVeterancy();require(v.award(10000,zero,3,"feudal_monarchy"),"Hero did not emerge on successful chance");
        String name=v.heroName;int before=calls.get();v.award(10000,zero,3,"feudal_monarchy");
        require(v.heroName.equals(name)&&v.heroGrowth==1&&v.heroLevel==2&&calls.get()>before,
            "Hero identity or independent level advancement was not preserved");
        v=RegimentVeterancy.load(v.save());require(v.heroAlive()&&v.heroSlot==3&&v.level==2
            &&v.heroLevel==2&&v.heroGrowth==1&&v.heroName.equals(name),"Hero identity or progression lost on reload");
        v.lostSlot(1,true);require(v.heroSlot==2,"Compaction shifted hero identity incorrectly");
        v.lostSlot(2,false);v.award(10000,zero,1,"feudal_monarchy");require(!v.heroAlive()&&v.heroName.equals(name),"Fallen hero resurrected into a replacement");
        v.award(1000000,random,1,"theocracy");require(v.level==10&&v.experience==0,"Level cap failed");
        require(RegimentVeterancy.load(new CompoundTag()).heroSlot==-1,"Legacy save invented a hero");
        var first=hero("First Blood");require(first.rollBonus("fight",1,1,false)==2&&first.rollBonus("fight",1,1,false)==0,"Opening bonus repeated");
        var last=hero("Last Stand");require(last.preventVirtualCasualty("fight",1)&&!last.preventVirtualCasualty("fight",1)&&last.preventVirtualCasualty("next",1),"Last Stand use/reset incorrect");
        var guardian=hero("Guardian");
        require(guardian.preventVirtualCasualty("battle-a",8),"Guardian did not save first soldier");
        require(!guardian.preventVirtualCasualty("battle-a",7),"Guardian saved more than one casualty in same engagement");
        guardian=RegimentVeterancy.load(guardian.save());
        require(!guardian.preventVirtualCasualty("battle-a",7),"Guardian protection reset after save/load");
        require(guardian.preventVirtualCasualty("battle-b",7),"Guardian did not reset on new engagement");
        guardian.lostSlot(guardian.heroSlot,false);
        require(!guardian.preventVirtualCasualty("battle-c",7),"Fallen Guardian still protected a soldier");
        require(!hero("Guardian").traitDescription().contains("detour"),"Guardian retains former movement restriction");
        require(hero("Duelist").rollBonus("fight",1,1,false)==2&&hero("Duelist").rollBonus("fight",2,1,false)==0,"Duelist ignored enemy count");
        require(hero("Flanker").rollBonus("fight",1,3,false)==2&&hero("Flanker").rollBonus("fight",1,2,false)==0,"Flanker activated without supporting regiments");
        require(hero("Bulwark").rollBonus("fight",1,1,true)==2&&hero("Bulwark").rollBonus("fight",1,1,false)==0,"Bulwark activated outside defense");
        var counter=hero("Countercharger");require(counter.counterLoss("fight")==1&&counter.counterLoss("fight")==0,"Countercharge repeated");
        var rally=hero("Rallying Standard");require(rally.rally("fight")==2&&rally.rally("fight")==0,"Rally repeated");
        var drill=hero("Veteran Drillmaster");drill.awardShared(10000,2,random,3,"theocracy");require(drill.experience==6000,"Drillmaster experience bonus missing");
        var pursuit=hero("Pursuer");pursuit.pursuitUntil=6000;require(pursuit.movement(5000)==1.5&&pursuit.movement(6000)==1,"Pursuit did not expire");
        require(hero("Cavalier").movement(0)==1.2,"Cavalier map bonus missing");
        Set<String> names=new HashSet<>();
        for(var type:KingdomIdentity.PRIMARY)for(int i=0;i<100;i++)require(names.add(HeroNames.generate(type.id(),random)),"Duplicate hero name");
        for(String trait:RegimentVeterancy.TRAITS)require(!hero(trait).traitDescription().isBlank(),"Trait lacks description: "+trait);
        for(int i=1;i<=10;i++)require(!RegimentVeterancy.rank(i).equals(RegimentVeterancy.rank(i-1)),"Rank insignia did not change");
        var company=new NpcKingdomManager.Kingdom("Audit");
        var holding=new NpcKingdomManager.Territory("Home","minecraft:overworld",0,0);
        var patrol=new NpcKingdomManager.NpcPatrol("Audit 1",holding,0,"INFANTRY");patrol.veterans=hero("Guardian");patrol.veterans.level=5;company.patrols.add(patrol);
        var loaded=NpcKingdomManager.Kingdom.load(company.save());
        require(loaded.patrols.get(0).veterans.heroName.equals("Saved Hero")&&loaded.patrols.get(0).veterans.level==5,"NPC regiment progression not saved");
        System.out.println("Regiment heroes audit passed: fractional/shared XP, caps, hero chance/identity/death, Guardian first-casualty protection/persistence, ranks, twelve name traditions and trait conditions.");
    }
}
