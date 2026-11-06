package com.bannerclaim;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Temporary native minimap waypoints owned by one archived report at a time. */
final class XaeroSpyWaypoints {
    private record Handle(Object set,Object waypoint) {}
    private static final Map<String,List<Handle>> VISIBLE=new HashMap<>();
    private XaeroSpyWaypoints() {}
    static boolean enabled(String report){return VISIBLE.containsKey(report);}
    private static void remove(List<Handle> handles) throws ReflectiveOperationException {
        for(var it=handles.iterator();it.hasNext();){
            Handle handle=it.next();Object raw=handle.set.getClass().getMethod("getWaypoints").invoke(handle.set);
            if(!(raw instanceof Collection<?> collection))throw new IllegalStateException("Xaero waypoint collection is unavailable");
            collection.remove(handle.waypoint);it.remove();
        }
    }
    static void clearSession(){
        for(var handles:VISIBLE.values())try{remove(handles);}catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        VISIBLE.clear();
    }
    static void toggle(String report,long observed,List<SpyPosition> positions){
        if(report.isEmpty()||positions.isEmpty())return;
        List<Handle> added=new ArrayList<>();
        try {
            if(enabled(report)){
                remove(VISIBLE.get(report));VISIBLE.remove(report);return;
            }
            Class<?> sessionType=Class.forName("xaero.common.XaeroMinimapSession");
            Object session=sessionType.getMethod("getCurrentSession").invoke(null);
            if(session==null)throw new IllegalStateException("Xaero Minimap session is not ready");
            Object manager=sessionType.getMethod("getWaypointsManager").invoke(session);
            Object current=manager.getClass().getMethod("getCurrentWorld").invoke(manager);
            if(current==null)throw new IllegalStateException("No active Xaero waypoint world");
            Object container=current.getClass().getMethod("getContainer").invoke(current);
            Object rawWorlds=container.getClass().getMethod("getAllWorlds").invoke(container);
            if(!(rawWorlds instanceof Iterable<?> worlds))throw new IllegalStateException("Xaero dimension list is unavailable");
            Class<?> waypointType=Class.forName("xaero.common.minimap.waypoints.Waypoint");
            for(SpyPosition point:positions){
                ResourceLocation dimension=ResourceLocation.parse(point.dimension());Object world=null;
                for(Object candidate:worlds){
                    Object key=candidate.getClass().getMethod("getDimId").invoke(candidate);
                    if(key!=null&&dimension.equals(key.getClass().getMethod("location").invoke(key))){world=candidate;break;}
                }
                if(world==null)throw new IllegalStateException("Xaero has no waypoint world for "+point.dimension()+". Visit that dimension first.");
                Object set=world.getClass().getMethod("getCurrentSet").invoke(world);
                if(set==null){
                    world.getClass().getMethod("addSet",String.class).invoke(world,"waypoints");
                    world.getClass().getMethod("setCurrent",String.class).invoke(world,"waypoints");
                    set=world.getClass().getMethod("getCurrentSet").invoke(world);
                }
                if(set==null)throw new IllegalStateException("Xaero waypoint set is unavailable");
                String label="[Spy] "+point.name()+" (day "+observed/24000+", tick "+observed%24000+")";
                Object waypoint=waypointType.getConstructor(int.class,int.class,int.class,String.class,String.class,int.class)
                    .newInstance(point.x(),point.y(),point.z(),label,"S",6);
                waypointType.getMethod("setTemporary",boolean.class).invoke(waypoint,true);
                set.getClass().getMethod("add",waypointType).invoke(set,waypoint);
                added.add(new Handle(set,waypoint));
            }
            VISIBLE.put(report,added);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError exception){
            // Roll back partial creation. Retain any failed cleanup handles for another OFF attempt.
            if(!added.isEmpty()){
                try{remove(added);}catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
                if(!added.isEmpty())VISIBLE.put(report,added);
            }
            var player=Minecraft.getInstance().player;
            if(player!=null)player.sendSystemMessage(Component.literal("Cannot toggle spy minimap markers: "+exception.getMessage()));
        }
    }
}
