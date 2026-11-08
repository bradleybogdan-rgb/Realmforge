package com.bannerclaim;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.network.PacketDistributor;

/** Shared F6 / Xaero battalion slot choice and summaries; server owns the data. */
final class BattalionClientData {
    private static int activeSlot=1;
    private static final Map<Integer,BattalionSnapshotPayload.Slot> slots=new HashMap<>();
    private BattalionClientData(){}
    static int activeSlot(){return activeSlot;}
    static void selectSlot(int slot){if(slot>=1&&slot<=6)activeSlot=slot;}
    static String label(int slot){
        var data=slots.get(slot);
        return "Battalion "+slot+(data==null?" (empty)":" ("+data.members()+" regiments)");
    }
    static void request(){
        PacketDistributor.sendToServer(new BattalionOrderPayload("list",activeSlot,List.of()));
    }
    static void receive(BattalionSnapshotPayload snapshot){
        slots.clear();
        for(var slot:snapshot.slots())if(slot.number()>=1&&slot.number()<=6)
            slots.put(slot.number(),slot);
        var screen=net.minecraft.client.Minecraft.getInstance().screen;
        if(screen instanceof RegimentWheelScreen wheel)wheel.refreshBattalionLabels();
        if(screen instanceof MapRegimentOrdersScreen orders)orders.refreshBattalionLabels();
    }
    static void clear(){activeSlot=1;slots.clear();}
}
