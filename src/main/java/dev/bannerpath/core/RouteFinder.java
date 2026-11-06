package dev.bannerpath.core;

import java.util.*;
import static dev.bannerpath.core.Grid.Pos;

/** Standalone 3D grid-based A*: no Minecraft calls, safe on immutable snapshots. */
public final class RouteFinder {
    public record Route(List<Pos> points, boolean reached, int expanded, long nanos) {
        public Route { points = List.copyOf(points); }
    }
    private record Entry(Pos pos, double g, double f) {}
    private static final int[][] DIRS = {{1,0},{-1,0},{0,1},{0,-1}};
    private RouteFinder() {}
    public static Route find(Grid grid, Pos start, Pos goal, int budget, int step, int drop) {
        long t0=System.nanoTime();
        if (budget<1||step<0||drop<0||!grid.open(start)||!grid.open(goal))
            return new Route(List.of(),false,0,System.nanoTime()-t0);
        PriorityQueue<Entry> q=new PriorityQueue<>(Comparator.comparingDouble(Entry::f));
        Map<Pos,Double> dist=new HashMap<>();Map<Pos,Pos> prev=new HashMap<>();
        Set<Pos> closed=new HashSet<>();
        q.add(new Entry(start,0,heuristic(start,goal)));dist.put(start,0.0);
        Pos best=start;double bestH=heuristic(start,goal);int expanded=0;
        while(!q.isEmpty()&&expanded<budget) {
            Entry cur=q.poll();
            if(cur.g()>dist.getOrDefault(cur.pos(),Double.POSITIVE_INFINITY)+1e-9||!closed.add(cur.pos()))continue;
            expanded++;
            double h=heuristic(cur.pos(),goal);
            if(h<bestH){bestH=h;best=cur.pos();}
            if(cur.pos().equals(goal))return new Route(rebuild(prev,cur.pos()),true,expanded,System.nanoTime()-t0);
            for(int[] dir:DIRS)for(int dy=-drop;dy<=step;dy++){
                Pos dest=cur.pos().plus(dir[0],dy,dir[1]);
                if(!grid.open(dest)||closed.contains(dest))continue;
                // A rise requires sufficient vertical clearance at the source and along the transition.
                boolean clear=true;
                for(int k=1;k<=dy;k++)if(!grid.open(cur.pos().plus(0,k,0))){clear=false;break;}
                // When dropping, the destination column must be clear between the two feet positions.
                for(int k=dy+1;k<0;k++)if(!grid.open(dest.plus(0,k-dy,0))){clear=false;break;}
                if(!clear)continue;
                double nd=cur.g()+1+0.65*Math.abs(dy);
                if(nd>=dist.getOrDefault(dest,Double.POSITIVE_INFINITY))continue;
                dist.put(dest,nd);prev.put(dest,cur.pos());q.add(new Entry(dest,nd,nd+heuristic(dest,goal)));
            }
        }
        return new Route(rebuild(prev,best),false,expanded,System.nanoTime()-t0);
    }
    private static double heuristic(Pos a,Pos b){return Math.abs(a.x()-b.x())+Math.abs(a.z()-b.z())+0.65*Math.abs(a.y()-b.y());}
    private static List<Pos> rebuild(Map<Pos,Pos> prev,Pos at){ArrayList<Pos> r=new ArrayList<>();for(Pos p=at;p!=null;p=prev.get(p))r.add(p);Collections.reverse(r);return r;}
}
