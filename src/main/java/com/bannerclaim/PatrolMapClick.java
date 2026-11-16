package com.bannerclaim;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.Set;
import java.util.HashSet;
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
    private static final Map<String, int[]> destinations = new HashMap<>();
    private static final Map<String, String> destinationDimensions = new HashMap<>();
    private static final Map<String, int[]> coords = new HashMap<>();
    // A movement chain is displayed only for destinations still ahead of
    // the regiment. Completed nodes are removed from the map as it arrives.
    // A closed PATROL keeps its route but loses the temporary move marker.
    private static final Map<String, ArrayList<int[]>> travelRoutes = new HashMap<>();
    private static final Set<String> patrolCircuits = new HashSet<>();
    private PatrolMapClick() {}
    static void clearSession() {
        selected=null;dimension=null;order="waypoint";holdingPending=false;selectedGroup=List.of();
        lastLeft=lastRight=false;destinations.clear();destinationDimensions.clear();coords.clear();
        travelRoutes.clear();patrolCircuits.clear();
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

    /** Uses Xaero's authoritative cursor-to-block mapping, not an estimated zoom transform. */
    static int[] mapCoordinates(GuiMap map){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return null;
        try{
            int x=readInt(map,"mouseBlockPosX"),z=readInt(map,"mouseBlockPosZ");
            int y=readInt(map,"mouseBlockPosY");
            if(Math.abs(x)>=29999984||Math.abs(z)>=29999984)return null;
            return new int[]{x,Math.max(mc.level.getMinBuildHeight(),
                Math.min(mc.level.getMaxBuildHeight()-1,y)),z};
        }catch(ReflectiveOperationException|LinkageError ex){
            if(mc.player!=null)mc.player.displayClientMessage(Component.literal(
                "Cannot read Xaero map cursor: "+ex.getMessage()),false);
            return null;
        }
    }

    /** Immediate map orders: keep group offsets, with NO Xaero minimap waypoint.
     * Server still verifies ownership and validates each destination. */
    static boolean issueGroupAt(List<PatrolSnapshot.Marker> group,String action,int x,int y,int z){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||group.isEmpty())return false;
        String dim=mc.level.dimension().location().toString();
        List<PatrolSnapshot.Marker> valid=group.stream()
            .filter(m->MapRegimentCommands.commandable(m)&&m.dimension().equals(dim)).toList();
        if(valid.isEmpty())return false;
        double cx=0,cz=0;
        for(var regiment:valid){cx+=regiment.x();cz+=regiment.z();}
        cx/=valid.size();cz/=valid.size();
        int sent=0;
        for(var regiment:valid){
            int tx=(int)Math.round(x+regiment.x()-cx);
            int tz=(int)Math.round(z+regiment.z()-cz);
            if(Math.abs(tx)>=29999984||Math.abs(tz)>=29999984)continue;
            String name=stripPatrolLabel(regiment.name());
            PacketDistributor.sendToServer(new PatrolPacket(action,name,dim,tx,y,tz));
            destinationDimensions.put(name,dim);
            updateRouteMarker(name,action,tx,y,tz);
            sent++;
        }
        if(mc.player!=null&&sent>0)V24Quiet.suppressLocalOrderToast(mc.player,
            Component.literal(sent+" regiment(s): "+action.replace('_',' ')),true);
        return sent>0;
    }

    /** Xaero World Map-only icons; nothing is ever registered as a minimap waypoint. */
    record Destination(String name,int x,int z){}
    static List<Destination> worldMapDestinations(String dimension){
        List<Destination> out=new ArrayList<>();
        for(var entry:destinations.entrySet()){
            if(!dimension.equals(destinationDimensions.get(entry.getKey())))continue;
            int[] at=entry.getValue();
            out.add(new Destination(entry.getKey(),at[0],at[2]));
        }
        return out;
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
                                destinationDimensions.put(name,dimension);
                                updateRouteMarker(name,order,tx,y,tz);
                            }
                            if(mc.player!=null)mc.player.displayClientMessage(Component.literal(
                                order+": "+selectedGroup.size()+" regiment(s) ordered as a group"),true);
                        }else{
                            PacketDistributor.sendToServer(new PatrolPacket(order,selected,dimension,x,y,z));
                            if(!holdingPending){
                                destinationDimensions.put(selected,dimension);
                                updateRouteMarker(selected,order,x,y,z);
                            }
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

    /** A closed patrol loop is a route visualization, not a destination icon.
     * Queued moves preserve their next target. A replacement move clears the
     * old chain. Never infer completion from the order click itself. */
    private static void updateRouteMarker(String name,String action,int x,int y,int z){
        action = V25RouteModes.mapMarkerAction(action);
        if("patrol_close".equals(action)){
            patrolCircuits.add(name);
            removeDestination(name);
            return;
        }
        if("patrol_waypoint".equals(action)){
            // Adding a new leg opens a previously closed patrol; show the
            // active next waypoint again until it is re-closed.
            patrolCircuits.remove(name);
            ArrayList<int[]> route=travelRoutes.computeIfAbsent(name,k->new ArrayList<>());
            if(route.size()<RegimentRouteMath.MAX_WAYPOINTS)
                route.add(new int[]{x,y,z});
            if(!patrolCircuits.contains(name)&&!route.isEmpty()&&!destinations.containsKey(name))
                addDestination(name,route.get(0)[0],route.get(0)[1],route.get(0)[2]);
            return;
        }
        patrolCircuits.remove(name);
        ArrayList<int[]> route=new ArrayList<>();
        route.add(new int[]{x,y,z});
        travelRoutes.put(name,route);
        addDestination(name,x,y,z);
    }
    private static void addDestination(String name,int x,int y,int z){
        // Only the native world-map element provider renders this small
        // position marker. Creating a Xaero minimap Waypoint here would leave
        // a saved waypoint and clutter the 3D world/minimap.
        destinations.put(name,new int[]{x,y,z});
        coords.put(name,new int[]{x,y,z});
    }

    private static void removeDestination(String name){
        destinations.remove(name);
        coords.remove(name);
        destinationDimensions.remove(name);
    }

    public static void onSnapshot(java.util.List<PatrolSnapshot.Entry> patrols){
        for(var entry:patrols)destinationDimensions.put(entry.name(),entry.dimension());
        for(String name:List.copyOf(travelRoutes.keySet())){
            PatrolSnapshot.Entry entry=patrols.stream()
                .filter(p->p.name().equals(name)).findFirst().orElse(null);
            if(entry==null||"FOLLOW".equals(entry.order())){
                removeDestination(name);
                travelRoutes.remove(name);patrolCircuits.remove(name);
                continue;
            }
            // Patrol remains visible as a loop, but displays no temporary
            // move icon, even as the unit repeatedly crosses old waypoints.
            if(patrolCircuits.contains(name)){
                removeDestination(name);
                continue;
            }
            ArrayList<int[]> remaining=travelRoutes.get(name);
            boolean advanced=false;
            while(!remaining.isEmpty()){
                int[] target=remaining.get(0);
                if(!RegimentVisualRoutePolicy.reached(entry.x(),entry.z(),
                    target[0],target[2],RegimentRouteMath.WAYPOINT_RADIUS))break;
                remaining.remove(0);advanced=true;
            }
            if(remaining.isEmpty()){
                removeDestination(name);
                travelRoutes.remove(name);
            }else if(advanced||!destinations.containsKey(name)){
                int[] next=remaining.get(0);
                addDestination(name,next[0],next[1],next[2]);
            }
        }
    }
}
