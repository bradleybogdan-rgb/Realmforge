package com.bannerclaim;

public final class HoldVariationAudit {
    private static int checks;
    private static void require(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        String base="bannerclaim_rohan_keep72_tier1_outpost";
        String tier2="bannerclaim_rohan_keep72_tier2_fort";
        String existing=HoldVariationPlan.select(base,"","minecraft:overworld",12,42);
        require(HoldVariationPlan.procedural(existing),"new hold uses v1");
        require(HoldVariationPlan.base(existing).equals(base),"recover baseline");
        require(HoldVariationPlan.select(base,existing,"other",0,0).equals(existing),"pinned across restart and move");
        require(HoldVariationPlan.select(base,base,"minecraft:overworld",12,42).equals(base),"legacy same tier unchanged");
        require(!HoldVariationPlan.select(tier2,existing,"minecraft:overworld",12,42).equals(existing),"upgrade changes design");
        require(HoldVariationPlan.select(base,"","minecraft:overworld",12,42).equals(existing),"deterministic founding");
        java.util.Set<String> ids=new java.util.HashSet<>();
        java.util.Set<Integer> rotations=new java.util.HashSet<>();
        java.util.Set<Integer> crestTypes=new java.util.HashSet<>();
        for(int i=0;i<100;i++){
            String id=HoldVariationPlan.select(base,"","minecraft:overworld",i*256-8000,i*300+500);
            ids.add(id);long seed=HoldVariationPlan.seed(id);
            rotations.add(HoldVariationPlan.rotation(seed,41,41,20,20));
            require(HoldVariationPlan.rotation(seed,41,41,14,13)==0,"off-center core stays pinned");
            require(HoldVariationPlan.rotation(seed,41,43,20,21)==0,"rectangular footprint stays pinned");
            for(int r=0;r<4;r++){
                require(HoldVariationPlan.x(20,20,41,r)==20&&HoldVariationPlan.z(20,20,41,r)==20,"central core remains");
                int x=HoldVariationPlan.x(3,8,41,r),z=HoldVariationPlan.z(3,8,41,r);
                require(HoldVariationPlan.x(x,z,41,(4-r)%4)==3&&HoldVariationPlan.z(x,z,41,(4-r)%4)==8,"rotations invert");
            }
            for(int x=1;x<40;x++)for(int z=1;z<40;z++)crestTypes.add(HoldVariationPlan.crest(seed,x,z,41,41));
        }
        require(ids.size()==100,"sample sites have distinct seeds");
        require(rotations.size()==4,"all four orientations represented");
        require(crestTypes.size()==4,"all crest designs represented");
        String[] cultures={"desert_sultanate","woodland_ranger","rohan","orcish","dwarven","elvish","undead","demon"};
        String[] suffix={"outpost","fort","keep","castle"};
        java.util.Set<String> aliases=new java.util.HashSet<>();
        for(String culture:cultures)for(int tier=1;tier<=4;tier++){
            String alias=HoldVariationPlan.culturalBase(culture,tier);
            String id=HoldVariationPlan.select(alias,"", "minecraft:overworld",-32,64);
            require(aliases.add(alias),"each culture and tier has a separate template identity");
            require(HoldVariationPlan.riverstoneAlias(id),"new ID selects authored family");
            require(HoldVariationPlan.resourceBase(id).equals("bannerclaim_riverstone_tier"+tier+"_"+suffix[tier-1]),"correct authored asset for every culture");
            require(HoldVariationPlan.select(alias,id,"minecraft:overworld",-32,64).equals(id),"stable new template across reload");
            require(!HoldVariationPlan.select(alias,base,"minecraft:overworld",-32,64).equals(base),"old keep72 moves to authored suite");
        }
        require(HoldVariationPlan.resourceBase(existing).equals(base),"old v1 IDs retain exact old resource");
        String alias=HoldVariationPlan.culturalBase("rohan",3);
        String old=alias+"_proc1_aabb";
        String fresh=HoldVariationPlan.select(alias,"","minecraft:overworld",5,6);
        require(HoldVariationPlan.structural(fresh)&&HoldVariationPlan.clearance(fresh)&&HoldVariationPlan.navigation(fresh)&&HoldVariationPlan.accessRepair(fresh)&&HoldVariationPlan.landings(fresh)&&!HoldVariationPlan.composition(fresh),"fresh L3 hold uses landing fix");
        String v6=alias+"_proc6_aabb";
        require(HoldVariationPlan.select(alias,v6,"minecraft:overworld",5,6).equals(v6),"saved v6 stays pinned");
        require(HoldVariationPlan.accessRepair(v6)&&!HoldVariationPlan.landings(v6),"v6 decoder unchanged");
        String v5=alias+"_proc5_aabb";
        require(HoldVariationPlan.select(alias,v5,"minecraft:overworld",5,6).equals(v5),"saved v5 stays pinned");
        require(HoldVariationPlan.navigation(v5)&&!HoldVariationPlan.accessRepair(v5),"v5 generator unchanged");
        String v4=alias+"_proc4_aabb";
        require(HoldVariationPlan.select(alias,v4,"minecraft:overworld",5,6).equals(v4),"saved v4 stays pinned");
        require(HoldVariationPlan.clearance(v4)&&!HoldVariationPlan.navigation(v4),"v4 generation unchanged");
        String v3=alias+"_proc3_aabb";
        require(HoldVariationPlan.select(alias,v3,"minecraft:overworld",5,6).equals(v3),"saved v3 stays pinned");
        require(HoldVariationPlan.composition(v3)&&!HoldVariationPlan.clearance(v3),"v3 decoder retained");
        String v2=alias+"_proc2_aabb";
        require(HoldVariationPlan.select(alias,v2,"minecraft:overworld",5,6).equals(v2),"saved v2 stays pinned");
        require(HoldVariationPlan.structural(v2)&&!HoldVariationPlan.composition(v2)&&HoldVariationPlan.seed(v2)==0xaabbL,"v2 decoder unchanged");
        require(HoldVariationPlan.select(alias,old,"minecraft:overworld",5,6).equals(old),"saved v1 hold unchanged");
        require(!HoldVariationPlan.structural(old)&&HoldVariationPlan.seed(old)==0xaabbL,"v1 seed parse retained");
        require(HoldVariationPlan.resourceBase(fresh).equals("bannerclaim_riverstone_tier3_keep"),"v2 resource alias");
        require(HoldVariationPlan.structural(HoldVariationPlan.select(HoldVariationPlan.culturalBase("rohan",4),old,"minecraft:overworld",5,6)),"tier upgrade selects v2");
        System.out.println("Hold variation audit passed: "+checks+" checks");
    }
}
