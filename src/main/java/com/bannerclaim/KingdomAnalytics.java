package com.bannerclaim;

import com.google.gson.JsonParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Bounded, save-persistent kingdom history from the 1.6 lineage. A sample is
 * taken at the end of each real or accelerated economic review. The existing
 * debugger remains the authoritative event-level simulation trace. */
final class KingdomAnalytics extends SavedData {
    private static final String DATA="bannerclaim_analytics"; // Retain the 1.6 saved-data key for old worlds.
    private static final SavedData.Factory<KingdomAnalytics> FACTORY=
        new SavedData.Factory<>(KingdomAnalytics::new,KingdomAnalytics::load,null);
    private final List<CompoundTag> samples=new ArrayList<>();
    private static KingdomAnalytics load(CompoundTag saved,HolderLookup.Provider registries){
        KingdomAnalytics data=new KingdomAnalytics();
        for(Tag tag:saved.getList("samples",Tag.TAG_COMPOUND))
            if(tag instanceof CompoundTag row)data.samples.add(row.copy());
        while(data.samples.size()>1024)data.samples.remove(0);
        return data;
    }
    private static KingdomAnalytics get(MinecraftServer server){
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY,DATA);
    }
    @Override public CompoundTag save(CompoundTag out,HolderLookup.Provider registries){
        ListTag rows=new ListTag();
        for(CompoundTag sample:samples)rows.add(sample.copy());
        out.put("samples",rows);return out;
    }
    static void sample(MinecraftServer server){
        KingdomAnalytics data=get(server);
        long cycle=NpcKingdomManager.simulationNow(server)/36_000L;
        CompoundTag row=new CompoundTag();row.putLong("cycle",cycle);
        row.putString("rows",FactionBlueprints.GSON.toJson(NpcKingdomManager.analyticsRows(server)));
        if(!data.samples.isEmpty()&&data.samples.get(data.samples.size()-1).getLong("cycle")==cycle)
            data.samples.remove(data.samples.size()-1);
        data.samples.add(row);
        while(data.samples.size()>1024)data.samples.remove(0);
        data.setDirty();
    }
    static Map<String,Object> snapshot(MinecraftServer server){
        List<Map<String,Object>> history=new ArrayList<>();
        for(CompoundTag row:get(server).samples){
            try{
                history.add(Map.of("cycle",row.getLong("cycle"),
                    "rows",JsonParser.parseString(row.getString("rows"))));
            }catch(RuntimeException malformed){/* A corrupt old row cannot break the world. */}
        }
        return Map.of("cycle",NpcKingdomManager.simulationNow(server)/36_000L,
            "current",NpcKingdomManager.analyticsRows(server),"history",history,
            "note","Up to 1024 snapshots. Counters refer to events, not unique battles.");
    }
    /** Event counters deliberately do not infer campaigns or troop movements
     * from kingdom treasury changes. */
    static void note(NpcKingdomManager.Kingdom kingdom,String text){
        String type=text.startsWith("CONQUEST Captured")?"captures":
            text.startsWith("COMBAT Defeated")?"fieldDefeats":
            text.startsWith("BATTLEFIELD WITHDRAWAL:")?"withdrawals":
            text.startsWith("POLITICS WAR DECLARED:")?"warDeclarations":
            text.startsWith("POLITICS EDICT ENACTED:")?"edictEnactments":
            text.startsWith("ECONOMY INFRASTRUCTURE RESTRUCTURE:")?"rebuilds":
            text.startsWith("ECONOMY INFRASTRUCTURE:")?"infrastructurePurchases":
            text.startsWith("FOREIGN WAR SUBSIDY: paid")?"subsidiesSent":
            text.startsWith("FOREIGN RECONNAISSANCE")?"reconReports":
            text.startsWith("FOREIGN POLICY ENACTED")?"politicalCommitments":"";
        if(!type.isEmpty())kingdom.analyticsTotals.putInt(type,
            kingdom.analyticsTotals.getInt(type)+1);
    }
}
