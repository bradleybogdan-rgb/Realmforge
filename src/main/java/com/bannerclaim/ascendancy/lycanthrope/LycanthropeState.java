package com.bannerclaim.ascendancy.lycanthrope;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class LycanthropeState {
    static final String ROOT="realmforge_home_range";

    record Mark(String dimension, Vec3 position, int passages, String latest, long visited) {}
    record Note(String kind,String text,long day) {}

    String lineage="";
    String coat="pine";
    int marks;
    int rites;
    final Map<String,Integer> modulations=new LinkedHashMap<>();
    final Map<String,int[]> ranks=new LinkedHashMap<>();
    final List<Mark> range=new ArrayList<>();
    final List<Note> journal=new ArrayList<>();

    static LycanthropeState load(Player player) {
        var state=new LycanthropeState();
        CompoundTag tag=player.getPersistentData().getCompound(ROOT);
        String lineage=tag.getString("lineage"), coat=tag.getString("coat");
        if(LycanthropeDesign.CATALOGUE.forms().stream().anyMatch(form->form.id().equals(lineage)))state.lineage=lineage;
        if(LycanthropeDesign.CATALOGUE.coats().stream().anyMatch(pelt->pelt.id().equals(coat)))state.coat=coat;
        state.marks=Math.clamp(tag.getInt("marks"),0,500);
        state.rites=Math.clamp(tag.getInt("rites"),0,10000);
        var mod=tag.getCompound("modulations");
        var tiers=tag.getCompound("ranks");
        for(var skill:LycanthropeDesign.CATALOGUE.skills()){
            int choice=mod.getInt(skill.id());
            if(choice>=1&&choice<=3)state.modulations.put(skill.id(),choice);
            int[] values=tiers.getIntArray(skill.id());
            if(values.length==6){
                for(int i=0;i<values.length;i++)values[i]=Math.clamp(values[i],0,4);
                state.ranks.put(skill.id(),values);
            }
        }
        for(var entry:tag.getList("range",10)){
            if(state.range.size()>=7||!(entry instanceof CompoundTag row))break;
            state.range.add(new Mark(row.getString("dimension"),new Vec3(row.getDouble("x"),
                    row.getDouble("y"),row.getDouble("z")),row.getInt("passages"),row.getString("latest"),row.getLong("visited")));
        }
        for(var entry:tag.getList("journal",10)){
            if(state.journal.size()>=16||!(entry instanceof CompoundTag row))break;
            state.journal.add(new Note(row.getString("kind"),row.getString("text"),row.getLong("day")));
        }
        return state;
    }

    int mod(String skill){return modulations.getOrDefault(skill,0);}
    int rank(String skill,int family){
        int[] values=ranks.get(skill);
        return values==null?0:values[family];
    }
    void note(String kind,String text,long day){
        journal.addFirst(new Note(kind,text,day));
        if(journal.size()>16)journal.removeLast();
    }
    void award(int amount){marks=Math.min(500,marks+amount);}

    void save(Player player){
        CompoundTag tag=new CompoundTag();
        tag.putString("lineage",lineage);tag.putString("coat",coat);
        tag.putInt("marks",marks);tag.putInt("rites",rites);
        CompoundTag mods=new CompoundTag(), upgrades=new CompoundTag();
        modulations.forEach(mods::putInt);ranks.forEach(upgrades::putIntArray);
        tag.put("modulations",mods);tag.put("ranks",upgrades);
        var markers=new net.minecraft.nbt.ListTag();
        for(var mark:range){
            CompoundTag row=new CompoundTag();
            row.putString("dimension",mark.dimension());row.putString("latest",mark.latest());
            row.putDouble("x",mark.position().x);row.putDouble("y",mark.position().y);row.putDouble("z",mark.position().z);
            row.putInt("passages",mark.passages());row.putLong("visited",mark.visited());
            markers.add(row);
        }
        var notes=new net.minecraft.nbt.ListTag();
        for(var note:journal){
            CompoundTag row=new CompoundTag();
            row.putString("kind",note.kind());row.putString("text",note.text());row.putLong("day",note.day());notes.add(row);
        }
        tag.put("range",markers);tag.put("journal",notes);
        player.getPersistentData().put(ROOT,tag);
    }
}
