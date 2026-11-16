package com.bannerclaim;
/** Standalone Java 21 verification of category, legacy and policy decisions. */
public final class RegimentTargetPolicyAudit {
    private RegimentTargetPolicyAudit(){}
    private static int assertions;
    private static void check(boolean okay,String reason){
        assertions++;if(!okay)throw new AssertionError(reason);
    }
    private static boolean allows(String mode,String entity,boolean monster,String role,
                                  boolean defense,boolean legacy){
        return RegimentTargetPolicy.allows(mode,entity,monster,role,defense,legacy);
    }
    public static void main(String[] args){
        check(RegimentTargetPolicy.classify("minecraft:creeper",true).equals("hostile"),"creeper");
        check(RegimentTargetPolicy.classify("minecraft:zombie",true).equals("hostile"),"zombie");
        check(RegimentTargetPolicy.classify("minecraft:wolf",false).equals("neutral"),"wolf");
        check(RegimentTargetPolicy.classify("minecraft:enderman",true).equals("neutral"),"enderman");
        check(RegimentTargetPolicy.classify("minecraft:spider",true).equals("neutral"),"spider");
        check(RegimentTargetPolicy.classify("minecraft:cow",false).equals("peaceful"),"cow");
        check(RegimentTargetPolicy.classify("modded:monster",true).equals("hostile"),"mod monster");
        check(RegimentTargetPolicy.classify("modded:creature",false).equals("peaceful"),"mod creature");
        for(String mode:new String[]{"hostile","neutral","mixed","custom"})
            check(RegimentTargetPolicy.validMode(mode),"valid mode "+mode);
        for(String mode:new String[]{"","hostiles","all","CUSTOM"})
            check(!RegimentTargetPolicy.validMode(mode),"reject mode "+mode);
        for(String rule:new String[]{"o","d","i"})
            check(RegimentTargetPolicy.validRule(rule),"valid rule "+rule);
        for(String rule:new String[]{"","offensive","O"})
            check(!RegimentTargetPolicy.validRule(rule),"reject rule "+rule);
        check(RegimentTargetPolicy.defaultRule("hostile").equals("offensive"),"hostile default");
        check(RegimentTargetPolicy.defaultRule("neutral").equals("defensive"),"neutral default");
        check(RegimentTargetPolicy.defaultRule("peaceful").equals("ignore"),"peaceful default");
        check(allows("","minecraft:zombie",true,"",false,true),"legacy allow");
        check(!allows("","minecraft:wolf",false,"",false,false),"legacy deny");
        check(allows(null,"minecraft:zombie",true,"",false,true),"null legacy");
        check(allows("hostile","minecraft:zombie",true,"",false,false),"hostile zombie");
        check(!allows("hostile","minecraft:wolf",false,"",false,true),"hostile blocks wolf");
        check(!allows("hostile","minecraft:spider",true,"",false,true),"hostile blocks spider");
        check(allows("hostile","minecraft:wolf",false,"",true,false),"hostile defense");
        check(allows("neutral","minecraft:spider",true,"",false,false),"neutral spider");
        check(allows("neutral","minecraft:wolf",false,"",false,false),"neutral wolf");
        check(!allows("neutral","minecraft:zombie",true,"",false,true),"neutral blocks zombie");
        check(allows("neutral","minecraft:zombie",true,"",true,false),"neutral defense");
        check(allows("mixed","minecraft:creeper",true,"",false,false),"mixed hostile");
        check(allows("mixed","minecraft:wolf",false,"",false,false),"mixed neutral");
        check(!allows("mixed","minecraft:cow",false,"",false,true),"mixed blocks cow");
        check(allows("mixed","minecraft:cow",false,"",true,false),"mixed defense");
        check(allows("custom","minecraft:creeper",true,"",false,false),"custom default offense");
        check(!allows("custom","minecraft:wolf",false,"",false,true),"custom default defensive");
        check(allows("custom","minecraft:wolf",false,"",true,false),"custom retaliation");
        check(!allows("custom","minecraft:cow",false,"",true,true),"custom ignore");
        check(allows("custom","minecraft:cow",false,"o",false,false),"custom offense");
        check(!allows("custom","minecraft:zombie",true,"d",false,true),"custom defense no attack");
        check(allows("custom","minecraft:zombie",true,"d",true,false),"custom defense retaliation");
        check(!allows("custom","minecraft:zombie",true,"i",true,true),"custom explicit ignore");
        check(!allows("invalid","minecraft:zombie",true,"o",true,true),"unknown mode");
        System.out.println("v25.4 target policy audit passed: "+assertions+" assertions");
    }
}
