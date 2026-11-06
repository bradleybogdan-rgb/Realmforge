package com.bannerclaim;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;

/** Display-name resolution and presentation repair without changing identity keys. */
public final class KingdomNamesAudit {
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        String id="bc_f5d0d80f40a1";Map<String,String> scoreboard=new HashMap<>();scoreboard.put(id,"Ambermark");
        Map<String,String> names=new HashMap<>();
        require(KingdomNames.playerName(scoreboard::get,id,names).equals("Ambermark"),"Scoreboard ID was displayed instead of Ambermark");
        require(scoreboard.containsKey(id),"Internal team identity changed");
        String old="Relations with "+id+"; "+id+"'s holdings. War with npc:eastfold.";
        String repaired=KingdomNames.rewrite(old,key->key.equals(id)?names.get(id):"Eastfold");
        require(repaired.equals("Relations with Ambermark; Ambermark's holdings. War with Eastfold."),"Legacy prose not repaired");
        String embedded="prefix_"+id+"_suffix";
        require(KingdomNames.rewrite(embedded,key->"Wrong").equals(embedded),"Replacement matched part of a different name");
        require(KingdomNames.rewrite(id,key->"Name $1 \\ Crown").equals("Name $1 \\ Crown"),"Replacement characters interpreted as regex");
        scoreboard.put(id,"Ambermark Realm");
        require(KingdomNames.playerName(scoreboard::get,id,names).equals("Ambermark Realm"),"Renamed kingdom label stale");
        scoreboard.remove(id);
        require(KingdomNames.playerName(scoreboard::get,id,names).equals("Ambermark Realm"),"Former kingdom lost remembered name");
        Class<?> state=Class.forName("com.bannerclaim.DiplomacyManager$State");
        var load=state.getDeclaredMethod("load",CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
        var save=state.getDeclaredMethod("save",CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);save.setAccessible(true);
        var field=state.getDeclaredField("kingdomNames");field.setAccessible(true);
        Object instance=load.invoke(null,new CompoundTag(),null);((Map<String,String>)field.get(instance)).put(id,"Ambermark");
        CompoundTag tag=(CompoundTag)save.invoke(instance,new CompoundTag(),null);
        Object restored=load.invoke(null,tag,null);
        require(((Map<String,String>)field.get(restored)).get(id).equals("Ambermark"),"Remembered names lost across restart");
        System.out.println("Kingdom name audit passed: display-name lookup, unchanged IDs, legacy prose, renames, former kingdoms and NBT persistence");
    }
}
