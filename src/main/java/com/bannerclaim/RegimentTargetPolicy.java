package com.bannerclaim;
import java.util.Set;
/** Dependency-free recovered v25.4 targeting decisions; caller enforces diplomacy. */
public final class RegimentTargetPolicy {
    private RegimentTargetPolicy(){}
    private static final Set<String> NEUTRAL=Set.of(
        "minecraft:bee","minecraft:wolf","minecraft:polar_bear","minecraft:goat",
        "minecraft:llama","minecraft:trader_llama","minecraft:panda","minecraft:dolphin",
        "minecraft:enderman","minecraft:piglin","minecraft:zombified_piglin",
        "minecraft:iron_golem","minecraft:spider","minecraft:cave_spider","minecraft:fox");
    public static boolean validMode(String mode){
        return "hostile".equals(mode)||"neutral".equals(mode)||"mixed".equals(mode)||"custom".equals(mode);
    }
    public static boolean validRule(String rule){
        return "o".equals(rule)||"d".equals(rule)||"i".equals(rule);
    }
    public static String classify(String id,boolean monster){
        return NEUTRAL.contains(id)?"neutral":monster?"hostile":"peaceful";
    }
    public static String defaultRule(String category){
        return switch(category){case "hostile"->"offensive";case "neutral"->"defensive";default->"ignore";};
    }
    /** Empty mode returns legacy; unknown nonempty mode fails closed. */
    public static boolean allows(String mode,String id,boolean monster,
                                 String override,boolean defending,boolean legacy){
        if(mode==null||mode.isBlank())return legacy;
        String category=classify(id,monster);
        return switch(mode){
            case "hostile"->"hostile".equals(category)||defending;
            case "neutral"->"neutral".equals(category)||defending;
            case "mixed"->!"peaceful".equals(category)||defending;
            case "custom"->{
                String rule=validRule(override)?switch(override){
                    case "o"->"offensive";case "d"->"defensive";default->"ignore";
                }:defaultRule(category);
                yield "offensive".equals(rule)||"defensive".equals(rule)&&defending;
            }
            default->false;
        };
    }
}
