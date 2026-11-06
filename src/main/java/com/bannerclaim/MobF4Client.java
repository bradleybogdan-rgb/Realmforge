package com.bannerclaim;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Parallel vanilla mob selection for HYW F4; never inserts mobs into BaseCombatEntity casts. */
public final class MobF4Client {
    private static Set<UUID> owned=Set.of();
    private static final Set<UUID> selected=new HashSet<>();
    private static final Map<UUID,BlockPos> destinations=new HashMap<>();
    private static String currentFormation="tight";
    private static int formationSpacing=3;
    private static float formationFacing=0;
    private static boolean facingLocked=false;
    private MobF4Client(){}
    public static void receive(MobF4SyncPayload data){
        owned=Set.copyOf(data.ids());selected.retainAll(owned);
        destinations.keySet().retainAll(owned);
    }
    public static void clear(){owned=Set.of();selected.clear();destinations.clear();
        currentFormation="tight";formationSpacing=3;formationFacing=0;facingLocked=false;}
    public static boolean controllable(Entity entity){return entity!=null&&owned.contains(entity.getUUID());}
    public static void begin(boolean append){if(!append)selected.clear();}
    public static void update(Entity entity,boolean inside){
        if(!controllable(entity))return;
        if(inside)selected.add(entity.getUUID());else selected.remove(entity.getUUID());
    }
    public static int count(){return selected.size();}
    /** Only client-visible UUIDs supplied by the server are highlighted. */
    public static Set<UUID> selectedIds(){return Set.copyOf(selected);}
    /** Predicted F4 destination for rendering, not a server-authoritative order. */
    public static BlockPos shownDestination(UUID id){return destinations.get(id);}
    public static void finishSelection(){
        Minecraft client=Minecraft.getInstance();
        if(!selected.isEmpty() && client.player!=null)
            client.player.displayClientMessage(Component.literal("HYW: "+selected.size()+" recruited vanilla mob unit(s) selected"),true);
    }
    /** Temporary action-bar feedback, not a claim that the server accepted an order. */
    public static void showOrderMode(String message){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null)mc.player.displayClientMessage(Component.literal("HYW mobs: "+message),true);
    }
    /** HYW's own formation controls: shape, spacing and facing use vetted existing order payloads. */
    public static void formation(String shape){
        if(selected.isEmpty())return;
        String name=MobFormationLayout.normalize(shape);
        currentFormation=name;
        send("form_"+name,BlockPos.ZERO,-1,false);
    }
    public static void spacing(int amount){
        if(!selected.isEmpty()){formationSpacing=Math.clamp(amount,1,32);
            send("spacing",BlockPos.ZERO,amount,false);}
    }
    public static void facing(float yaw){
        if(!selected.isEmpty() && Float.isFinite(yaw)){
            formationFacing=yaw;facingLocked=true;
            send("facing",BlockPos.ZERO,Float.floatToIntBits(yaw),false);
        }
    }
    /** HYW's E command supplies a world-space cursor point, not a direction vector. */
    public static void faceToward(net.minecraft.world.phys.Vec3 point){
        if(point==null || selected.isEmpty())return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return;
        double sumX=0,sumZ=0;
        int count=0;
        for(Entity entity:mc.level.entitiesForRendering()){
            if(selected.contains(entity.getUUID())){
                sumX+=entity.getX();sumZ+=entity.getZ();count++;
            }
        }
        if(count==0)return;
        double dx=point.x-sumX/count,dz=point.z-sumZ/count;
        if(dx*dx+dz*dz>0.001)
            facing((float)Math.toDegrees(Math.atan2(-dx,dz)));
    }
    public static void drag(BlockPos start,BlockPos end,boolean queue,float yaw){
        if(selected.isEmpty() || start==null || end==null)return;
        List<UUID> ids=new ArrayList<>(selected);
        ids.sort(UUID::compareTo);
        if(ids.size()>40)ids=ids.subList(0,40);
        for(int i=0;i<ids.size();i++){
            double t=ids.size()==1?0.5:(double)i/(ids.size()-1);
            BlockPos slot=BlockPos.containing(start.getX()*(1-t)+end.getX()*t,
                start.getY()*(1-t)+end.getY()*t,start.getZ()*(1-t)+end.getZ()*t);
            destinations.put(ids.get(i),slot);
        }
        PacketDistributor.sendToServer(new MobF4DragPayload(ids,start,end,queue,yaw));
    }
    private static void previewFormation(List<UUID> ids,BlockPos center){
        Minecraft mc=Minecraft.getInstance();
        double avgX=0,avgZ=0,maxWidth=2;
        int count=0;
        if(mc.level!=null){
            for(Entity entity:mc.level.entitiesForRendering()){
                if(!ids.contains(entity.getUUID()))continue;
                avgX+=entity.getX();avgZ+=entity.getZ();count++;
                maxWidth=Math.max(maxWidth,Math.min(24.0,entity.getBbWidth()+2.0));
            }
        }
        if(count==0){for(UUID id:ids)destinations.put(id,center);return;}
        avgX/=count;avgZ/=count;
        ids.sort(UUID::compareTo);
        double step=Math.max(maxWidth,formationSpacing);
        if(currentFormation.equals("loose")||currentFormation.equals("line_loose"))step*=1.7;
        double yaw=facingLocked?formationFacing:
            Math.toDegrees(Math.atan2(-(center.getX()-avgX),center.getZ()-avgZ));
        for(int index=0;index<ids.size();index++){
            MobFormationLayout.Slot slot=MobFormationLayout.slot(currentFormation,index,ids.size(),step);
            double[] delta=MobFormationLayout.rotate(slot,yaw);
            destinations.put(ids.get(index),BlockPos.containing(center.getX()+delta[0],center.getY(),center.getZ()+delta[1]));
        }
    }
    public static void send(String command,BlockPos pos,int targetId,boolean queue){
        if(selected.isEmpty())return;
        List<UUID> ids=new ArrayList<>(selected);
        if(ids.size()>40)ids=ids.subList(0,40);
        if(command.equals("cancel") || command.equals("hold"))
            for(UUID id:ids)destinations.remove(id);
        else if(pos!=null && (command.equals("move") || command.equals("attack_move")))
            previewFormation(ids,pos);
        else if(pos!=null && command.equals("patrol"))
            for(UUID id:ids)destinations.put(id,pos);
        PacketDistributor.sendToServer(new MobF4OrderPayload(command,ids,pos,targetId,queue));
    }
}
