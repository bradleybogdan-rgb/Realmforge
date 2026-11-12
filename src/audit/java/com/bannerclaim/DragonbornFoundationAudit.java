package com.bannerclaim;
import com.bannerclaim.ascendancy.progression.DragonbornGraph;
import java.util.*;
public final class DragonbornFoundationAudit {
    private static int checks;
    private static void ok(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        DragonbornGraph.validate();
        ok(DragonbornGraph.nodes().size()==7,"Seven foundation nodes");
        ok(DragonbornGraph.bloodlines().size()==5,"Five sealed bloodlines");
        for(var n:DragonbornGraph.nodes()){
            ok(n.id().startsWith("db_"),"Namespaced "+n.id());
            ok(!DragonbornGraph.check("vampire",Set.of(),Set.of(),99,n.id()).isEmpty(),"No cross-class unlock");
            ok(!DragonbornGraph.check("dragonborn",Set.of(n.id()),Set.of(),99,n.id()).isEmpty(),"No duplicate unlock");
        }
        ok(DragonbornGraph.check("dragonborn",Set.of(),Set.of(),1,"db_wyrmheart").isEmpty(),"Awakening unlocked");
        ok(DragonbornGraph.check("dragonborn",Set.of(),Set.of(),0,"db_wyrmheart").contains("points"),"No free purchase");
        ok(DragonbornGraph.check("dragonborn",Set.of(),Set.of(),1,"db_wings").contains("Requires"),"Prerequisite enforced");
        ok(DragonbornGraph.check("dragonborn",Set.of("db_wyrmheart"),Set.of(),1,"db_wings").contains("clue"),"Discovery enforced");
        ok(DragonbornGraph.check("dragonborn",Set.of("db_wyrmheart"),Set.of("high_roost"),1,"db_wings").isEmpty(),"Discovery opens wings");
        ok(DragonbornGraph.check("dragonborn",Set.of("db_wyrmheart","db_wings"),Set.of("freefall"),1,"db_glide").isEmpty(),"Glide unlocked");
        ok(DragonbornGraph.get("strata_wyrm")==null,"No premature bloodline purchase");
        ok(!DragonbornGraph.knownDiscovery("unknown"),"No invented discoveries");
        System.out.println("Dragonborn foundation audit passed: "+checks+" assertions");
    }
}
