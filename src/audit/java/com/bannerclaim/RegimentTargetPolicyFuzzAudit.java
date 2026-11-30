package com.bannerclaim;

import java.util.Set;
import java.util.Random;

/** Deterministic independent-oracle fuzz audit for the recovered pure policy helper. */
public final class RegimentTargetPolicyFuzzAudit {
    private RegimentTargetPolicyFuzzAudit() {}
    private static final Set<String> NEUTRAL = Set.of(
        "minecraft:bee","minecraft:wolf","minecraft:polar_bear","minecraft:goat",
        "minecraft:llama","minecraft:trader_llama","minecraft:panda","minecraft:dolphin",
        "minecraft:enderman","minecraft:piglin","minecraft:zombified_piglin",
        "minecraft:iron_golem","minecraft:spider","minecraft:cave_spider","minecraft:fox");
    private static int assertions;
    private static void check(boolean ok,String label){
        assertions++; if(!ok) throw new AssertionError(label);
    }
    private static String categoryOracle(String id,boolean monster){
        if(NEUTRAL.contains(id))return "neutral";
        if(monster)return "hostile";
        return "peaceful";
    }
    private static String defaultOracle(String category){
        if("hostile".equals(category))return "offensive";
        if("neutral".equals(category))return "defensive";
        return "ignore";
    }
    private static boolean decisionOracle(String mode,String id,boolean monster,String override,
                                         boolean defending,boolean legacy){
        if(mode==null||mode.trim().isEmpty())return legacy;
        String category=categoryOracle(id,monster);
        if("hostile".equals(mode))return category.equals("hostile")||defending;
        if("neutral".equals(mode))return category.equals("neutral")||defending;
        if("mixed".equals(mode))return !category.equals("peaceful")||defending;
        if("custom".equals(mode)){
            String rule;
            if("o".equals(override))rule="offensive";
            else if("d".equals(override))rule="defensive";
            else if("i".equals(override))rule="ignore";
            else rule=defaultOracle(category);
            return rule.equals("offensive")||rule.equals("defensive")&&defending;
        }
        return false;
    }
    public static void main(String[] args){
        Random random=new Random(0x254C0FFEE1L);
        String[] modes={null,""," ","hostile","neutral","mixed","custom","invalid","CUSTOM","all"};
        String[] ids={"minecraft:bee","minecraft:wolf","minecraft:polar_bear","minecraft:goat",
            "minecraft:llama","minecraft:trader_llama","minecraft:panda","minecraft:dolphin",
            "minecraft:enderman","minecraft:piglin","minecraft:zombified_piglin",
            "minecraft:iron_golem","minecraft:spider","minecraft:cave_spider","minecraft:fox",
            "minecraft:creeper","minecraft:zombie","modded:hostile","minecraft:cow","modded:creature"};
        String[] overrides={null,"","o","d","i","bad","offensive","O"};
        for(int i=0;i<100_000;i++){
            String mode=modes[random.nextInt(modes.length)];
            String id=ids[random.nextInt(ids.length)];
            boolean monster=random.nextBoolean();
            String override=overrides[random.nextInt(overrides.length)];
            boolean defending=random.nextBoolean(),legacy=random.nextBoolean();
            check(RegimentTargetPolicy.classify(id,monster).equals(categoryOracle(id,monster)),"classify #"+i);
            check(RegimentTargetPolicy.allows(mode,id,monster,override,defending,legacy)
                ==decisionOracle(mode,id,monster,override,defending,legacy),"decision #"+i);
        }
        System.out.println("v25.4 target policy fuzz audit passed: "+assertions+" assertions; 100000 seeded cases; seed 0x254C0FFEE1L");
    }
}
