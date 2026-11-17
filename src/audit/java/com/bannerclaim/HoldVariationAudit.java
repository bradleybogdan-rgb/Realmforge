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
        System.out.println("Hold variation audit passed: "+checks+" checks");
    }
}
