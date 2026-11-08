package com.bannerclaim;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import xaero.map.gui.GuiMap;

/** Two-click patrol orders on Xaero World Map. Xaero itself owns the map-to-world projection. */
@EventBusSubscriber(modid = BannerClaim.MODID, value = Dist.CLIENT)
public final class PatrolMapClick {
    private static String selected;
    private static String dimension;
    private static String order = "waypoint";
    private static List<PatrolSnapshot.Marker> selectedGroup=List.of();
    private static boolean lastLeft, lastRight, holdingPending;
    private static final Map<String, Object> destinations = new HashMap<>();
    private static final Map<String, int[]> coords = new HashMap<>();
    private PatrolMapClick() {}
    static void clearSession() {
        selected=null;dimension=null;order="waypoint";holdingPending=false;selectedGroup=List.of();
        lastLeft=lastRight=false;destinations.clear();coords.clear();
    }

    static boolean destinationPending(){return selected!=null;}
    public static String stripPatrolLabel(String label) {
        String name=label;
        int count=name.lastIndexOf(" (");
        if(count>0)name=name.substring(0,count);
        int role=name.lastIndexOf(" [");
        if(role>0 && name.endsWith("]"))name=name.substring(0,role);
        return name;
    }
    public static void begin(String label, String dim, String movement) {
        selectedGroup=List.of();holdingPending=false;
        order=movement;
        // Marker labels include the current troop count, e.g. "Northern Watch (5)".
        selected = stripPatrolLabel(label);
        dimension = dim;
        lastLeft = true; // don't treat the click closing the context menu as the destination
        lastRight = true;
    }

    /** Multi-selection map order. A single click supplies the destination
     * centroid; each regiment preserves its original X/Z offset rather than
     * stacking the entire group onto the same block. */
    static void beginGroup(List<PatrolSnapshot.Marker> markers,String movement){
        if(markers.isEmpty())return;
        String dim=markers.get(0).dimension();
        List<PatrolSnapshot.Marker> valid=markers.stream()
            .filter(m->m.dimension().equals(dim)&&MapRegimentCommands.commandable(m)).toList();
        if(valid.isEmpty())return;
        selectedGroup=List.copyOf(valid);holdingPending=false;
        selected=stripPatrolLabel(valid.get(0).name());
        dimension=dim;order=movement;
        lastLeft=lastRight=true;
    }

    /** Unlike patrol movement, Ledger establishment arms before the map is opened.
     * The selection survives closing the embedded Ledger, until the player
     * opens Xaero's World Map and chooses a real map coordinate. */
    public static void beginHolding(String name,String dim){
        selected=name;dimension=dim;order="hold_found";holdingPending=true;selectedGroup=List.of();
        lastLeft=lastRight=true;
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null)mc.player.displayClientMessage(Component.literal(
            "Establish "+name+": open Xaero World Map and left-click the site. Right-click to cancel."),false);
    }

    private static int readInt(Object target, String name) throws ReflectiveOperationException {
        Field f = GuiMap.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.getInt(target);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return;
        long window = mc.getWindow().getWindow();
        boolean left = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean right = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        if (selected != null) {
            if (!(mc.screen instanceof GuiMap map)) { if(!holdingPending)selected = null; }
            else if (right && !lastRight) {
                selected=null;holdingPending=false;selectedGroup=List.of();
            }
            else if (left && !lastLeft) {
                try {
                    int x = readInt(map, "mouseBlockPosX");
                    int z = readInt(map, "mouseBlockPosZ");
                    int y = readInt(map, "mouseBlockPosY");
                    if (mc.level != null && mc.level.dimension().location().toString().equals(dimension)
                            && Math.abs(x) < 29999984 && Math.abs(z) < 29999984) {
                        y = Math.max(mc.level.getMinBuildHeight(), Math.min(mc.level.getMaxBuildHeight()-1, y));
                        if(!selectedGroup.isEmpty()){
                            double cx=0,cz=0;
                            for(var regiment:selectedGroup){cx+=regiment.x();cz+=regiment.z();}
                            cx/=selectedGroup.size();cz/=selectedGroup.size();
                            for(var regiment:selectedGroup){
                                int tx=(int)Math.round(x+regiment.x()-cx);
                                int tz=(int)Math.round(z+regiment.z()-cz);
                                if(Math.abs(tx)>=29999984||Math.abs(tz)>=29999984)continue;
                                String name=stripPatrolLabel(regiment.name());
                                PacketDistributor.sendToServer(new PatrolPacket(order,name,dimension,tx,y,tz));
                                if(!order.equals("patrol_close"))addDestination(name,tx,y,tz);
                            }
                            if(mc.player!=null)mc.player.displayClientMessage(Component.literal(
                                order+": "+selectedGroup.size()+" regiment(s) ordered as a group"),true);
                        }else{
                            PacketDistributor.sendToServer(new PatrolPacket(order,selected,dimension,x,y,z));
                            if(!holdingPending&&!order.equals("patrol_close"))addDestination(selected,x,y,z);
                            if(mc.player!=null)mc.player.displayClientMessage(Component.literal(
                                holdingPending?"Requested construction of "+selected+" at "+x+", "+z+" — server validating cost and clearance"
                                    :order+": "+selected+" to "+x+", "+z),true);
                        }
                    }
                } catch (ReflectiveOperationException | LinkageError ex) {
                    if (mc.player != null) mc.player.displayClientMessage(Component.literal("Cannot read Xaero map coordinates: " + ex.getMessage()), false);
                }
                selected=null;holdingPending=false;selectedGroup=List.of();
            }
        }
        lastLeft = left;
        lastRight = right;
    }

    private static void addDestination(String name, int x, int y, int z) {
        try {
            Object set = waypointSet();
            if (set == null) return;
            removeDestination(name);
            Class<?> waypointType = Class.forName("xaero.common.minimap.waypoints.Waypoint");
            Object waypoint = waypointType.getConstructor(int.class,int.class,int.class,String.class,String.class,int.class)
                    .newInstance(x,y,z,"[Patrol] " + name,"P",2);
            waypointType.getMethod("setTemporary",boolean.class).invoke(waypoint,true);
            set.getClass().getMethod("add", waypointType).invoke(set,waypoint);
            destinations.put(name,waypoint);
            coords.put(name,new int[]{x,y,z});
        } catch (ReflectiveOperationException | LinkageError ignored) { }
    }

    private static Object waypointSet() throws ReflectiveOperationException {
        Class<?> sessionType = Class.forName("xaero.common.XaeroMinimapSession");
        Object session = sessionType.getMethod("getCurrentSession").invoke(null);
        if (session == null) return null;
        Object manager = sessionType.getMethod("getWaypointsManager").invoke(session);
        Object world = manager.getClass().getMethod("getCurrentWorld").invoke(manager);
        return world == null ? null : world.getClass().getMethod("getCurrentSet").invoke(world);
    }

    private static void removeDestination(String name) {
        Object waypoint = destinations.remove(name);
        coords.remove(name);
        if (waypoint == null) return;
        try {
            Object set = waypointSet();
            if (set != null) {
                Object list = set.getClass().getMethod("getWaypoints").invoke(set);
                if (list instanceof java.util.Collection<?> collection) collection.remove(waypoint);
            }
        } catch (ReflectiveOperationException | LinkageError ignored) { }
    }

    public static void onSnapshot(java.util.List<PatrolSnapshot.Entry> patrols) {
        for (String name : java.util.List.copyOf(destinations.keySet())) {
            PatrolSnapshot.Entry entry = patrols.stream().filter(p -> p.name().equals(name)).findFirst().orElse(null);
            int[] target = coords.get(name);
            if (entry == null || (target != null && Math.hypot(entry.x()-target[0], entry.z()-target[2]) <= 2)) removeDestination(name);
        }
    }
}
