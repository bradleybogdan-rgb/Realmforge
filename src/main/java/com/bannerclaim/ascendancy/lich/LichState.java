package com.bannerclaim.ascendancy.lich;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class LichState {
    static final String KEY="realmforge_phylactery";
    static final int CAPACITY=24;
    static final String[] ECHOES={"Fierce","Still","Hollow"};
    record Anchor(String dimension,BlockPos pos) {}
    record Note(String title,String text) {}

    Anchor anchor;
    int reserve, ink, inscriptions, returns, coherence=56;
    float debt;
    long due;
    boolean returnPending;
    long fracturedUntil;
    String finish="verdigris";
    final int[] echoes=new int[3];
    final int[] plinths={0,1,2,3,4};
    final ItemStack[] relics={ItemStack.EMPTY,ItemStack.EMPTY};
    final Map<String,Integer> modulations=new LinkedHashMap<>();
    final Map<String,int[]> ranks=new LinkedHashMap<>();
    final List<Note> journal=new ArrayList<>();

    static LichState load(Player p){
        LichState state=new LichState();
        CompoundTag tag=p.getPersistentData().getCompound(KEY);
        if(tag.contains("anchor")){
            CompoundTag anchor=tag.getCompound("anchor");
            if(!anchor.getString("dimension").isBlank())state.anchor=new Anchor(anchor.getString("dimension"),BlockPos.of(anchor.getLong("pos")));
        }
        int[] stored=tag.getIntArray("echoes");
        for(int i=0;i<Math.min(3,stored.length);i++)state.echoes[i]=Math.clamp(stored[i],0,CAPACITY);
        state.reserve=Math.clamp(tag.getInt("reserve"),0,2);
        state.ink=Math.clamp(tag.getInt("ink"),0,500);
        state.inscriptions=Math.clamp(tag.getInt("inscriptions"),0,10000);
        state.returns=Math.clamp(tag.getInt("returns"),0,10000);
        if(tag.contains("coherence"))state.coherence=Math.clamp(tag.getInt("coherence"),0,100);
        state.debt=Math.clamp(tag.getFloat("debt"),0,16);
        state.due=tag.getLong("due");
        state.returnPending=tag.getBoolean("returnPending");
        state.fracturedUntil=tag.getLong("fracturedUntil");
        int[] plinths=tag.getIntArray("plinths");
        if(plinths.length==5&&java.util.Arrays.stream(plinths).allMatch(index->index>=0&&index<5)
                &&java.util.Arrays.stream(plinths).distinct().count()==5)
            System.arraycopy(plinths,0,state.plinths,0,5);
        var shelf=tag.getCompound("relics");
        for(int i=0;i<state.relics.length;i++)
            state.relics[i]=ItemStack.parseOptional(p.registryAccess(),shelf.getCompound("slot"+i));
        String finish=tag.getString("finish");
        if(LichDesign.CATALOGUE.finishes().stream().anyMatch(f->f.id().equals(finish)))state.finish=finish;
        var mods=tag.getCompound("modulations");
        var ranks=tag.getCompound("ranks");
        for(var art:LichDesign.CATALOGUE.skills()){
            int mod=mods.getInt(art.id());
            if(mod>=1&&mod<=3)state.modulations.put(art.id(),mod);
            int[] values=ranks.getIntArray(art.id());
            if(values.length!=6)continue;
            for(int i=0;i<6;i++)values[i]=Math.clamp(values[i],0,4);
            state.ranks.put(art.id(),values);
        }
        for(var entry:tag.getList("journal",10)){
            if(state.journal.size()>=16||!(entry instanceof CompoundTag note))break;
            state.journal.add(new Note(note.getString("title"),note.getString("text")));
        }
        return state;
    }

    int rank(String skill,int family){
        int[] values=ranks.get(skill);
        return values==null?0:values[family];
    }

    void note(String title,String detail){
        journal.addFirst(new Note(title,detail));
        if(journal.size()>16)journal.removeLast();
    }

    void save(Player p){
        CompoundTag tag=new CompoundTag();
        if(anchor!=null){
            var entry=new CompoundTag();
            entry.putString("dimension",anchor.dimension());
            entry.putLong("pos",anchor.pos().asLong());
            tag.put("anchor",entry);
        }
        tag.putIntArray("echoes",echoes);
        tag.putIntArray("plinths",plinths);
        tag.putInt("reserve",reserve);
        tag.putInt("ink",ink);
        tag.putInt("inscriptions",inscriptions);
        tag.putInt("returns",returns);
        tag.putInt("coherence",coherence);
        tag.putFloat("debt",debt);
        tag.putLong("due",due);
        tag.putBoolean("returnPending",returnPending);
        tag.putLong("fracturedUntil",fracturedUntil);
        tag.putString("finish",finish);
        var shelf=new CompoundTag();
        for(int i=0;i<relics.length;i++)if(!relics[i].isEmpty())
            shelf.put("slot"+i,relics[i].save(p.registryAccess()));
        tag.put("relics",shelf);
        var mods=new CompoundTag();
        modulations.forEach(mods::putInt);
        tag.put("modulations",mods);
        var tiers=new CompoundTag();
        ranks.forEach(tiers::putIntArray);
        tag.put("ranks",tiers);
        var notes=new net.minecraft.nbt.ListTag();
        for(Note note:journal){
            var entry=new CompoundTag();
            entry.putString("title",note.title());entry.putString("text",note.text());notes.add(entry);
        }
        tag.put("journal",notes);
        p.getPersistentData().put(KEY,tag);
    }
}
