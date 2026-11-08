package com.bannerclaim;

import java.util.List;
import java.util.Set;

/** Framework-free graph regression test. Run with javac/java; no in-game commands. */
public final class RegimentEngagementGraphTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        RegimentEngagementGraph graph=new RegimentEngagementGraph();
        Set<String> units=Set.of("n:A","n:B","n:C","p:D");
        check(graph.components(units,0).size()==4,"independent regiments stay independent");
        graph.observe("n:A","n:B",100);
        graph.observe("n:C","n:B",100); // One-way targets must link both sides.
        List<Set<String>> linked=graph.components(units,100);
        check(linked.size()==2,"transitive engagement grouping");
        check(linked.contains(Set.of("n:A","n:B","n:C")),"target chain contains all sides");
        check(graph.linked("n:B","n:A",699),"reverse link within grace");
        check(graph.linked("n:B","n:A",700),"grace valid at 600 ticks");
        check(!graph.linked("n:B","n:A",701),"grace expires at tick 601");
        graph.observe("n:A","n:B",700);
        check(graph.components(units,701).size()==3,"expired link splits while other persists");
        graph.observe("n:A","n:B",1300);
        check(graph.components(units,1300).size()==3,"renewal restores pair");
        check(graph.components(Set.of("n:A","p:D"),1300).size()==2,"removed member prunes links");
        check(graph.linkCount()==0,"prunes missing roster member links");
        graph.clear();
        check(graph.linkCount()==0,"clear session");
        System.out.println("Engagement graph tests passed");
    }
}
