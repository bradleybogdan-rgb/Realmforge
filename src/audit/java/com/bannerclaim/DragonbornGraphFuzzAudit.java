package com.bannerclaim;
import com.bannerclaim.ascendancy.progression.DragonbornGraph;
import java.util.*;
public final class DragonbornGraphFuzzAudit {
    private static long checks;
    private static void ok(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    private static boolean expected(String primary, Set<String> unlocked, Set<String> discovered, int points, String id) {
        var n=DragonbornGraph.get(id);
        if(n==null || !"dragonborn".equals(primary) || unlocked.contains(id) || points<n.cost()) return false;
        if(!n.parent().isBlank() && !unlocked.contains(n.parent())) return false;
        if(!n.clue().isBlank() && !discovered.contains(n.clue())) return false;
        return true;
    }
    public static void main(String[] args) {
        DragonbornGraph.validate();
        Set<String> ids=new HashSet<>();
        for(var n:DragonbornGraph.nodes()) ok(ids.add(n.id()),"unique node "+n.id());
        Set<String> blood=new HashSet<>();
        for(var b:DragonbornGraph.bloodlines()) ok(blood.add(b.id()),"unique bloodline "+b.id());
        ok(!DragonbornGraph.knownDiscovery(null),"null clue rejected");
        ok(!DragonbornGraph.knownDiscovery(""),"empty clue rejected");
        ok(!DragonbornGraph.knownDiscovery("unknown"),"unknown clue rejected");
        for(String clue:List.of("deep_echo","high_roost","survived_blow","ember_witness","freefall"))
            ok(DragonbornGraph.knownDiscovery(clue),"known clue "+clue);
        try { DragonbornGraph.nodes().clear(); ok(false,"nodes immutable"); }
        catch(UnsupportedOperationException expected){ ok(true,"nodes immutable"); }
        try { DragonbornGraph.bloodlines().clear(); ok(false,"bloodlines immutable"); }
        catch(UnsupportedOperationException expected){ ok(true,"bloodlines immutable"); }
        Random r=new Random(0x52464D4554414452L);
        String[] nodeIds=ids.toArray(String[]::new);
        String[] clues={"deep_echo","high_roost","survived_blow","ember_witness","freefall","unknown"};
        for(int i=0;i<50000;i++) {
            Set<String> u=new HashSet<>(),d=new HashSet<>();
            for(String id:nodeIds) if(r.nextBoolean())u.add(id);
            for(String c:clues) if(r.nextBoolean())d.add(c);
            String primary=r.nextInt(4)==0?"vampire":"dragonborn";
            String id=nodeIds[r.nextInt(nodeIds.length)];
            int points=r.nextInt(3);
            boolean exp=expected(primary,u,d,points,id);
            boolean actual=DragonbornGraph.check(primary,u,d,points,id).isEmpty();
            ok(actual==exp,"decision fuzz "+i);
            checks++;
        }
        for(int i=0;i<10000;i++) {
            String id="missing_"+i;
            ok(!DragonbornGraph.check("dragonborn",Set.of(),Set.of(),999,id).isEmpty(),"unknown id "+i);
        }
        System.out.println("DragonbornGraph fuzz audit passed: "+checks+" assertions");
    }
}
