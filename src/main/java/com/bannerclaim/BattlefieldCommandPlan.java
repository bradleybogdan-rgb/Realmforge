package com.bannerclaim;

import java.util.*;
import java.util.function.BiPredicate;

/** BF1: one deterministic allocation per owner per physical field battle. No world writes. */
final class BattlefieldCommandPlan {
    record Unit(String id, UUID owner, int x, int z, int strength, boolean commandable) {}
    record Order(String target, int x, int z, boolean marching) {}
    static boolean yields(boolean ai, boolean deployed, boolean retreating, String mission,
                          boolean artillery, boolean routed) {
        return !ai || !deployed || retreating || artillery || routed
            || Set.of("WITHDRAW", "REORGANIZE", "REORG_PENDING", "HOLD").contains(mission);
    }
    static Map<String,Order> plan(Collection<Unit> input, Map<String,Order> prior,
            BiPredicate<UUID,UUID> hostile) {
        List<Unit> units=input.stream().filter(u->u.strength()>0)
            .sorted(Comparator.comparing(Unit::id)).toList();
        Map<UUID,List<Unit>> sides=new TreeMap<>();
        for(Unit u:units)if(u.commandable())sides.computeIfAbsent(u.owner(),k->new ArrayList<>()).add(u);
        Map<String,Order> out=new TreeMap<>();
        for(var side:sides.entrySet()){
            Map<String,Integer> committed=new HashMap<>();
            List<Unit> enemies=units.stream().filter(e->!side.getKey().equals(e.owner())
                &&hostile.test(side.getKey(),e.owner())).toList();
            for(Unit u:side.getValue()){
                Unit best=null,old=null;double bestScore=Double.POSITIVE_INFINITY,oldScore=bestScore;
                Order previous=prior.get(u.id());
                for(Unit e:enemies){
                    double d=Math.hypot((double)e.x()-u.x(),(double)e.z()-u.z());
                    double score=d+24.0*committed.getOrDefault(e.id(),0)/Math.max(1,e.strength());
                    if(score<bestScore){best=e;bestScore=score;}
                    if(previous!=null&&previous.target().equals(e.id())){old=e;oldScore=score;}
                }
                if(old!=null&&oldScore<=bestScore+12.0)best=old;
                if(best==null)continue;
                committed.merge(best.id(),u.strength(),Integer::sum);
                double dx=(double)best.x()-u.x(),dz=(double)best.z()-u.z(),distance=Math.hypot(dx,dz);
                boolean marching=distance>8.0;
                int x=marching?(int)Math.round(best.x()-dx/distance*4.0):u.x();
                int z=marching?(int)Math.round(best.z()-dz/distance*4.0):u.z();
                if(previous!=null&&previous.target().equals(best.id())&&previous.marching()==marching
                    &&Math.hypot((double)x-previous.x(),(double)z-previous.z())<6.0){x=previous.x();z=previous.z();}
                out.put(u.id(),new Order(best.id(),x,z,marching));
            }
        }
        return Collections.unmodifiableMap(out);
    }
}
