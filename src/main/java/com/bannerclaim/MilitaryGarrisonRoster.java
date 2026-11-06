package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** Authoritative individual soldiers in a holding. Never mint troops on transfer.
 * The source scroll and the full editable UnitSpec follow the soldier both ways. */
final class MilitaryGarrisonRoster {
    private MilitaryGarrisonRoster() {}
    static final String DEFAULT_ITEM="hundred_years_war:scroll_warrior";
    static final class Soldier {
        final UUID id;
        final FactionBlueprints.UnitSpec spec;
        final ItemStack scroll;
        final int veteranLevel, veteranExperience;
        Soldier(UUID id,FactionBlueprints.UnitSpec spec,ItemStack scroll) {
            this(id,spec,scroll,0,0);
        }
        Soldier(UUID id,FactionBlueprints.UnitSpec spec,ItemStack scroll,int level,int experience) {
            this.veteranLevel=Math.max(0,Math.min(10,level));
            this.veteranExperience=Math.max(0,experience);
            this.id=id;
            this.spec=spec==null?new FactionBlueprints.UnitSpec(DEFAULT_ITEM):spec.copy();
            this.scroll=scroll==null?null:scroll.copyWithCount(1);
        }
        static Soldier legacy(String id) {
            return new Soldier(UUID.randomUUID(),new FactionBlueprints.UnitSpec(
                id==null||id.isBlank()?DEFAULT_ITEM:id),null);
        }
        String item(){return spec.item==null||spec.item.isBlank()?DEFAULT_ITEM:spec.item;}
        CompoundTag save(HolderLookup.Provider registries) {
            CompoundTag n=new CompoundTag();n.putUUID("id",id);
            n.putString("spec",FactionBlueprints.GSON.toJson(spec));
            n.putInt("veteranLevel",veteranLevel);n.putInt("veteranExperience",veteranExperience);
            if(scroll!=null&&!scroll.isEmpty())n.put("stack",scroll.save(registries));
            return n;
        }
        static Soldier load(CompoundTag n,HolderLookup.Provider registries) {
            UUID id=n.hasUUID("id")?n.getUUID("id"):UUID.randomUUID();
            FactionBlueprints.UnitSpec spec;
            try {spec=FactionBlueprints.GSON.fromJson(n.getString("spec"),FactionBlueprints.UnitSpec.class);}
            catch(RuntimeException ignored){spec=null;}
            if(spec==null)spec=new FactionBlueprints.UnitSpec(n.getString("item"));
            if(spec.item==null||spec.item.isBlank())spec.item=DEFAULT_ITEM;
            return new Soldier(id,spec,n.contains("stack",Tag.TAG_COMPOUND)
                ?ItemStack.parseOptional(registries,n.getCompound("stack")):null,
                n.getInt("veteranLevel"),n.getInt("veteranExperience"));
        }
    }
    /** NPC holdings only store scroll item IDs, so they can use registry-free NBT. */
    static ListTag saveBare(List<Soldier> soldiers){
        ListTag list=new ListTag();
        for(Soldier soldier:soldiers){
            CompoundTag n=new CompoundTag();n.putUUID("id",soldier.id);
            n.putString("spec",FactionBlueprints.GSON.toJson(soldier.spec));
            n.putInt("veteranLevel",soldier.veteranLevel);
            n.putInt("veteranExperience",soldier.veteranExperience);list.add(n);
        }
        return list;
    }
    static List<Soldier> loadBare(ListTag list){
        List<Soldier> soldiers=new ArrayList<>();
        for(Tag item:list)if(item instanceof CompoundTag n){
            FactionBlueprints.UnitSpec spec;
            try{spec=FactionBlueprints.GSON.fromJson(n.getString("spec"),FactionBlueprints.UnitSpec.class);}
            catch(RuntimeException ignored){spec=null;}
            if(spec==null)spec=new FactionBlueprints.UnitSpec(DEFAULT_ITEM);
            soldiers.add(new Soldier(n.hasUUID("id")?n.getUUID("id"):UUID.randomUUID(),spec,
                null,n.getInt("veteranLevel"),n.getInt("veteranExperience")));
        }
        return soldiers;
    }
    static ListTag save(List<Soldier> soldiers,HolderLookup.Provider registries){
        ListTag list=new ListTag();for(Soldier soldier:soldiers)list.add(soldier.save(registries));return list;
    }
    static List<Soldier> load(ListTag list,HolderLookup.Provider registries){
        List<Soldier> soldiers=new ArrayList<>();
        for(Tag n:list)if(n instanceof CompoundTag tag)soldiers.add(Soldier.load(tag,registries));
        return soldiers;
    }
    static void reconcile(List<Soldier> soldiers,int count){
        int desired=Math.max(0,Math.min(500,count));
        while(soldiers.size()>desired)soldiers.remove(soldiers.size()-1);
        while(soldiers.size()<desired) {
            int slot=soldiers.size();
            soldiers.add(Soldier.legacy(slot%4==0?"hundred_years_war:scroll_archer":DEFAULT_ITEM));
        }
    }
}
