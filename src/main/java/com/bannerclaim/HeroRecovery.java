package com.bannerclaim;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Source-level recovery of the 1.6 named-hero casualty system. The fallen
 * soldier is removed normally; a surviving hero is saved ONCE and can only
 * return after several strategic reviews and at a secure friendly holding.
 * No currency is created, and no other fallen soldier is revived. */
final class HeroRecovery extends SavedData {
    private static final String DATA="bannerclaim_hero_recovery";
    private static final SavedData.Factory<HeroRecovery> FACTORY=
        new SavedData.Factory<>(HeroRecovery::new,HeroRecovery::load,null);
    private final List<CompoundTag> pending=new ArrayList<>();

    private static HeroRecovery load(CompoundTag tag,HolderLookup.Provider registries){
        HeroRecovery recovery=new HeroRecovery();
        for(Tag saved:tag.getList("pending",Tag.TAG_COMPOUND))
            if(saved instanceof CompoundTag entry&&recovery.pending.size()<256)
                recovery.pending.add(entry.copy());
        return recovery;
    }
    private static HeroRecovery get(MinecraftServer server){
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY,DATA);
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        ListTag list=new ListTag();
        for(CompoundTag entry:pending)list.add(entry.copy());
        tag.put("pending",list);return tag;
    }
    /** Called before the original company's roster removes a hero casualty. */
    static void fall(MinecraftServer server,RegimentVeterancy veterans,int slot,
                     UUID owner,String npc,String dimension,int x,int z,
                     FactionBlueprints.UnitSpec spec,UUID soldierId,ItemStack originalScroll){
        if(server==null||veterans==null||!veterans.heroAlive()||veterans.heroSlot!=slot)return;
        RegimentVeterancy hero=veterans.takeHero(0);
        int previous=hero.heroDefeats;
        int roll=server.overworld().random.nextInt(100)+1;
        String outcome=HeroInjuries.outcome(roll,previous);
        hero.heroDefeats=previous+1;
        if(!outcome.equals("Death")&&!outcome.equals("Recovered")
            &&!hero.injuries.contains(outcome))hero.injuries.add(outcome);
        String kingdom=npc==null||npc.isBlank()?DiplomacyManager.kingdomName(server,owner):npc;
        WorldChronicle.publish(server,"Military",kingdom,"",dimension,x,z,
            hero.heroName+" falls in battle",
            outcome.equals("Death")?hero.heroName+" has died in battle.":
                hero.heroName+" survived with "+outcome.toLowerCase(java.util.Locale.ROOT)+".",
            outcome.equals("Death")?"Their service has ended.":
                "Recovery and return to a secure friendly holding are pending.",2);
        if(outcome.equals("Death"))return;
        HeroRecovery state=get(server);
        for(CompoundTag entry:state.pending)
            if(entry.getCompound("hero").hasUUID("heroId")&&
                    entry.getCompound("hero").getUUID("heroId").equals(hero.heroId))return;
        if(state.pending.size()>=256)return; // Bound persisted work and corruption risk.
        CompoundTag entry=new CompoundTag();
        entry.put("hero",hero.save());
        entry.putUUID("owner",owner==null?new UUID(0,0):owner);
        entry.putUUID("soldier",soldierId==null?UUID.randomUUID():soldierId);
        entry.putString("npc",npc==null?"":npc);
        entry.putString("dimension",dimension==null?"":dimension);
        entry.putInt("x",x);entry.putInt("z",z);
        if(spec==null)spec=new FactionBlueprints.UnitSpec("hundred_years_war:scroll_warrior");
        entry.putString("spec",FactionBlueprints.GSON.toJson(spec));
        if(originalScroll!=null&&!originalScroll.isEmpty())
            entry.put("stack",originalScroll.save(server.registryAccess()));
        int cycles=outcome.equals("Recovered")?3:6;
        if(hero.injuries.contains("Old wound"))cycles+=3;
        entry.putLong("ready",NpcKingdomManager.simulationNow(server)+cycles*36_000L);
        state.pending.add(entry);state.setDirty();
    }
    /** Invoked once per economic review, including accelerated simulations. */
    static void tick(MinecraftServer server){
        HeroRecovery state=get(server);
        if(state.pending.isEmpty())return;
        long now=NpcKingdomManager.simulationNow(server);
        for(CompoundTag entry:new ArrayList<>(state.pending)){
            if(now<entry.getLong("ready"))continue;
            boolean complete=entry.getString("npc").isBlank()
                ?PatrolManager.returnHero(server,entry):NpcKingdomManager.returnHero(server,entry);
            if(complete){state.pending.remove(entry);state.setDirty();}
        }
    }
    static List<Map<String,Object>> summary(ServerPlayer viewer){
        List<Map<String,Object>> result=new ArrayList<>();
        long now=NpcKingdomManager.simulationNow(viewer.server);
        for(CompoundTag entry:get(viewer.server).pending){
            if(!entry.hasUUID("owner"))continue;
            if(!entry.getUUID("owner").equals(viewer.getUUID())&&!viewer.hasPermissions(2))continue;
            RegimentVeterancy hero=RegimentVeterancy.load(entry.getCompound("hero"));
            long left=Math.max(0,(entry.getLong("ready")-now+35_999L)/36_000L);
            result.add(Map.of("name",hero.heroName,"kingdom",entry.getString("npc"),
                "cyclesRemaining",left,"details",hero.details()));
        }
        return result;
    }
}
