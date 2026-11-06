package com.bannerclaim;
import java.util.*;
import java.util.function.BiFunction;
/** Bounded planar room search. Unloaded, unroofed and unsupported cells are exterior. */
final class PrivateRoomRules {
    enum Cell { OPEN, WALL, BED, EXTERIOR }
    record Point(int x,int z) {}
    static boolean lowObstacle(double height){return height<=0.25;}
    static boolean enclosed(BiFunction<Integer,Integer,Cell> cells){
        Set<Point> seen=new HashSet<>();ArrayDeque<Point> todo=new ArrayDeque<>();todo.add(new Point(0,0));boolean bed=false;
        while(!todo.isEmpty()){
            Point p=todo.removeFirst();if(!seen.add(p))continue;
            if(Math.abs(p.x)>8||Math.abs(p.z)>8||seen.size()>128)return false;
            Cell cell=cells.apply(p.x,p.z);
            if(cell==Cell.EXTERIOR)return false;
            if(cell==Cell.BED){bed=true;if(p.x!=0||p.z!=0)continue;}
            if(cell==Cell.WALL)continue;
            todo.add(new Point(p.x+1,p.z));todo.add(new Point(p.x-1,p.z));todo.add(new Point(p.x,p.z+1));todo.add(new Point(p.x,p.z-1));
        }
        return bed;
    }
    private PrivateRoomRules() {}
}
