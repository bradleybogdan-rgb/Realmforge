package com.bannerclaim;

import java.util.*;

public final class BattlefieldCommandPlanAudit {
    static final UUID A=new UUID(0,1), B=new UUID(0,2), C=new UUID(0,3);
    static int checks;
    static BattlefieldCommandPlan.Unit u(String id,UUID owner,int x,int z,int n,boolean ai){return new BattlefieldCommandPlan.Unit(id,owner,x,z,n,ai);}
    static boolean hostile(UUID a,UUID b){return a.equals(A)&&b.equals(B)||a.equals(B)&&b.equals(A);}
    static Map<String,BattlefieldCommandPlan.Order> p(List<BattlefieldCommandPlan.Unit> units,Map<String,BattlefieldCommandPlan.Order> prior){return BattlefieldCommandPlan.plan(units,prior,BattlefieldCommandPlanAudit::hostile);}
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    public static void main(String[] args){
        var north=u("north",A,0,-60,10,true);var south=u("south",A,0,60,10,true);var enemy=u("enemy",B,0,0,10,true);
        var base=List.of(north,south,enemy);var orders=p(base,Map.of());
        check(orders.size()==3,"both sides receive independent orders");
        check(orders.get("north").target().equals("enemy")&&orders.get("south").target().equals("enemy"),"opposite approaches share target");
        check(orders.get("north").z()<0&&orders.get("south").z()>0,"no forced regroup or crossing");
        var six=List.of(u("a1",A,-60,0,10,true),u("a2",A,-60,0,10,true),u("a3",A,-60,0,10,true),u("b1",B,0,-5,10,true),u("b2",B,0,0,10,true),u("b3",B,0,5,10,true));
        var s=p(six,Map.of());check(s.size()==6,"six-regiment engagement");
        check(Set.of(s.get("a1").target(),s.get("a2").target(),s.get("a3").target()).size()==3,"commitment spreads assignments");
        var shuffled=new ArrayList<>(six);Collections.reverse(shuffled);check(s.equals(p(shuffled,Map.of())),"input order deterministic");
        check(s.equals(p(six,s)),"stable unchanged frame");
        check(p(List.of(north,u("neutral",C,0,-59,10,true)),Map.of()).isEmpty(),"neutral cannot be targeted");
        var player=u("player",B,0,0,10,false);var manual=p(List.of(north,player),Map.of());check(manual.size()==1&&manual.get("north").target().equals("player"),"player visible but never commanded");
        check(p(List.of(north,u("dead",B,0,0,0,false)),orders).isEmpty(),"dead target releases tactical order");
        check(p(List.of(north,south),orders).isEmpty(),"battle resolution releases all orders");
        var reinforcement=u("reinforce",A,30,-10,10,true);check(p(List.of(north,south,enemy,reinforcement),orders).containsKey("reinforce"),"reinforcements enter allocation");
        check(!p(List.of(u("north",A,0,-60,10,false),enemy),orders).containsKey("north"),"protected regiment releases order");
        check(!p(List.of(u("north",A,0,-5,10,true),enemy),orders).get("north").marching(),"near contact stops march");
        var moved=p(List.of(north,u("enemy",B,0,2,10,true)),orders);check(moved.get("north").equals(orders.get("north")),"small enemy movement no replan");
        check(!p(List.of(north,u("enemy",B,0,30,10,true)),orders).get("north").equals(orders.get("north")),"large enemy movement updates destination");
        check(!BattlefieldCommandPlan.yields(true,true,false,"OFFENSIVE",false,false),"ordinary AI available");
        for(String mission:List.of("WITHDRAW","REORGANIZE","REORG_PENDING","HOLD"))check(BattlefieldCommandPlan.yields(true,true,false,mission,false,false),"preserve "+mission);
        check(BattlefieldCommandPlan.yields(true,true,true,"OFFENSIVE",false,false),"side withdrawal wins");
        check(BattlefieldCommandPlan.yields(true,true,false,"OFFENSIVE",false,true),"local rout wins");
        check(BattlefieldCommandPlan.yields(true,true,false,"OFFENSIVE",true,false),"artillery excluded until role tactics");
        check(BattlefieldCommandPlan.yields(true,false,false,"OFFENSIVE",false,false),"virtual unit not commanded");
        check(BattlefieldCommandPlan.yields(false,true,false,"OFFENSIVE",false,false),"non-AI unit not commanded");
        System.out.println("TOTAL "+checks+" checks");
    }
}
