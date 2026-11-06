package com.bannerclaim;

import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Xaero's waypoints are client-side. Only names matching the player's saved patrols are synchronized. */
@EventBusSubscriber(modid = BannerClaim.MODID, value = Dist.CLIENT)
public final class XaeroPatrolWaypoints {
    private static List<PatrolSnapshot.Entry> patrols = List.of();
    private static final Map<String,String> lastSent = new HashMap<>();
    private static int ticks;
    public static void update(List<PatrolSnapshot.Entry> list) {
        patrols=List.copyOf(list);
        Set<String> names=new HashSet<>();
        for(var patrol:patrols)names.add(patrol.name());
        lastSent.keySet().retainAll(names);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null || ++ticks%200!=0 || patrols.isEmpty())return;
        try {
            Class<?> sessionType=Class.forName("xaero.common.XaeroMinimapSession");
            Object session=sessionType.getMethod("getCurrentSession").invoke(null);if(session==null)return;
            Object manager=sessionType.getMethod("getWaypointsManager").invoke(session);
            Object world=manager.getClass().getMethod("getCurrentWorld").invoke(manager);if(world==null)return;
            Object set=world.getClass().getMethod("getCurrentSet").invoke(world);if(set==null)return;
            Object collection=set.getClass().getMethod("getWaypoints").invoke(set);
            if(!(collection instanceof Iterable<?> waypoints))return;
            String dimension=mc.level.dimension().location().toString();
            for(Object waypoint:waypoints) {
                String name=(String)waypoint.getClass().getMethod("getName").invoke(waypoint);
                for(PatrolSnapshot.Entry patrol:patrols) {
                    if(!patrol.dimension().equals(dimension)
                        || !patrol.name().equalsIgnoreCase(name) || name.startsWith("[Patrol] "))continue;
                    int x=((Number)waypoint.getClass().getMethod("getX").invoke(waypoint)).intValue();
                    int y=((Number)waypoint.getClass().getMethod("getY").invoke(waypoint)).intValue();
                    int z=((Number)waypoint.getClass().getMethod("getZ").invoke(waypoint)).intValue();
                    String signature=dimension+":"+x+":"+y+":"+z;
                    if(!signature.equals(lastSent.get(patrol.name()))) {
                        PacketDistributor.sendToServer(new PatrolPacket("waypoint",patrol.name(),dimension,x,y,z));
                        lastSent.put(patrol.name(),signature);
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError ignored) { /* Xaero may not be installed or its API may differ. */ }
    }
}
