package com.bannerclaim.ascendancy.progression;

import java.util.*;

/** Thirty independent six-diamond engines. Ranks are owned per skill, never global.
 * A tertiary is a large diamond with four levels; zero microscopic tier nodes
 * appear on the main atlas. The server enforces two family selections per skill.
 */
public final class VampireAugments {
    public static final List<String> FAMILIES=List.of("tempo","economy","reach","duration","force","control");
    public record Key(String owner,String family,int tier) {}
    public static String id(String owner,String family,int tier){return "aug_"+owner+"__"+family+"_"+tier;}
    public static Key parse(String id){
        if(id==null||!id.startsWith("aug_"))return null;
        int split=id.lastIndexOf("__"),rankSep=id.lastIndexOf('_');
        if(split<5||rankSep<=split+2)return null;
        String owner=id.substring(4,split),fam=id.substring(split+2,rankSep);
        var skill=VampireWebDesign.skill(owner);
        if(skill==null||skill.tertiaries().stream().noneMatch(f->f.id().equals(fam)))return null;
        try{int tier=Integer.parseInt(id.substring(rankSep+1));return tier>=1&&tier<=4?new Key(owner,fam,tier):null;}
        catch(NumberFormatException e){return null;}
    }
    public static boolean isAugment(String id){return parse(id)!=null;}
    public static int level(Set<String> owned,String owner,String family){
        for(int i=4;i>=1;i--)if(owned.contains(id(owner,family,i)))return i;
        return 0;
    }
    /** Deprecated compatibility method; old global stat aggregation must not leak into v2. */
    public static int total(Set<String> owned,String family){return 0;}
    public static int bloodCost(Set<String> owned,String skill,int base){
        return Math.max(0,base-level(owned,skill,"economy"));
    }
    public static int cooldown(Set<String> owned,String skill,int ticks){
        return Math.max(1,(int)Math.ceil(ticks*(1-.05*level(owned,skill,"tempo"))));
    }
    public static int duration(Set<String> owned,String skill,int ticks){
        return Math.max(1,(int)Math.round(ticks*(1+.10*level(owned,skill,"duration"))));
    }
    public static double reach(Set<String> owned,String skill,double blocks){
        return blocks*(1+.08*level(owned,skill,"reach"));
    }
    public static float force(Set<String> owned,String skill,float original){
        return original*(float)(1+.05*level(owned,skill,"force"));
    }
    public static int control(Set<String> owned,String skill,int ticks){
        return Math.max(1,(int)Math.round(ticks*(1+.10*level(owned,skill,"control"))));
    }
    public static float recovery(Set<String> owned){return 1.0f;} // no global passive stat inflation
    public static int veil(Set<String> owned){return 0;} // retired generic tree
    private VampireAugments(){}
}
