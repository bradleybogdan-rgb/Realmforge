package com.bannerclaim;

import com.bannerclaim.ascendancy.progression.DragonbornProgressRules;
import java.util.Random;

/** Deterministic Java 21 bounds/regression audit for Dragonborn progress rules. */
public final class DragonbornProgressRulesAudit {
    private static long assertions;
    private static void check(boolean ok,String name){
        assertions++;if(!ok)throw new AssertionError(name);
    }
    private static String randomKey(Random r,int length){
        StringBuilder s=new StringBuilder(length);
        for(int i=0;i<length;i++)s.append((char)r.nextInt(0x10000));
        return s.toString();
    }
    public static void main(String[] args){
        check(!DragonbornProgressRules.validStoredDiscovery(null),"null key");
        check(!DragonbornProgressRules.validStoredDiscovery(""),"empty key");
        check(!DragonbornProgressRules.validStoredDiscovery("   "),"blank key");
        check(DragonbornProgressRules.validStoredDiscovery("deep_echo"),"normal key");
        check(DragonbornProgressRules.validStoredDiscovery("x".repeat(64)),"64-unit key");
        check(!DragonbornProgressRules.validStoredDiscovery("x".repeat(65)),"65-unit key");
        check(DragonbornProgressRules.canDiscover("dragonborn","deep_echo",true,false),"valid discovery");
        check(!DragonbornProgressRules.canDiscover("vampire","deep_echo",true,false),"wrong calling");
        check(!DragonbornProgressRules.canDiscover("dragonborn","unknown",false,false),"unknown clue");
        check(!DragonbornProgressRules.canDiscover("dragonborn","deep_echo",true,true),"duplicate clue");
        check(!DragonbornProgressRules.canDiscover("dragonborn"," ",true,false),"malformed clue");
        check(!DragonbornProgressRules.canUnlockGenericSkill("dragonborn"),"Dragonborn generic purchase gate");
        check(DragonbornProgressRules.canUnlockGenericSkill("vampire"),"other class generic purchase");
        check(!DragonbornProgressRules.canSelectArchetype("dragonborn"),"Dragonborn archetype gate");
        check(DragonbornProgressRules.canSelectArchetype("vampire"),"other class archetype");
        check(DragonbornProgressRules.rewardPoints(0,1)==1,"discovery point");
        check(DragonbornProgressRules.rewardPoints(99999,1)==100000,"point cap");
        check(DragonbornProgressRules.rewardPoints(100000,1)==100000,"saturated cap");
        check(DragonbornProgressRules.rewardPoints(-9,-2)==0,"negative normalization");

        Random r=new Random(0x5246445241475052L);
        for(int i=0;i<50000;i++){
            int length=r.nextInt(100);
            String key=randomKey(r,length);
            boolean expected=length>0&&length<=64&&!key.isBlank();
            check(DragonbornProgressRules.validStoredDiscovery(key)==expected,"key fuzz "+i);
        }
        for(int i=0;i<50000;i++){
            int points=r.nextInt(),amount=r.nextInt();
            long expected=Math.min(100000L,(long)Math.max(0,points)+(long)Math.max(0,amount));
            check(DragonbornProgressRules.rewardPoints(points,amount)==(int)expected,"point fuzz "+i);
        }
        System.out.println("Dragonborn progress rules audit passed: "+assertions+" assertions");
    }
}
