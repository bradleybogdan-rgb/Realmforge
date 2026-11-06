package dev.bannerpath.core;

import java.util.*;
import static dev.bannerpath.core.Grid.Pos;
/** Repeatable offline routing benchmark; reports real metrics, not extrapolated TPS. */
public final class Benchmark {
    public static void main(String[] args){
        int side=128, runs=100, budget=30000;
        if(args.length>0)runs=Integer.parseInt(args[0]);
        byte[] cells=new byte[side*3*side];
        for(int z=0;z<side;z++)for(int x=0;x<side;x++){
            boolean wall=(x==32||x==64||x==96)&&z!=16&&z!=64&&z!=112;
            if(!wall)cells[(1*side+z)*side+x]=1;
        }
        Grid g=new Grid(0,0,0,side,3,side,cells);
        for(int i=0;i<20;i++)RouteFinder.find(g,new Pos(3,1,3),new Pos(124,1,124),budget,1,2);
        long[] times=new long[runs];long expansions=0;int completed=0;
        for(int i=0;i<runs;i++){
            var r=RouteFinder.find(g,new Pos(3,1,3),new Pos(124,1,124),budget,1,2);
            times[i]=r.nanos();expansions+=r.expanded();if(r.reached())completed++;
        }
        Arrays.sort(times);
        System.out.printf(Locale.ROOT,"runs=%d success=%d/%d expanded_mean=%.1f median_ms=%.3f p95_ms=%.3f max_ms=%.3f%n",
            runs,completed,runs,(double)expansions/runs,times[runs/2]/1e6,times[Math.min(runs-1,(int)Math.ceil(runs*.95)-1)]/1e6,times[runs-1]/1e6);
    }
}
