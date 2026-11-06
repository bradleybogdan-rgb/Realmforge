package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Short-lived, witnessed, player-specific local observations. Nothing here
 * changes renown, diplomacy, familiarity, the Chronicle or noticeboards.
 * No per-villager state, chunk loads, background scans or persistent NBT.
 */
final class VillageMomentTracker {
    static void clearSession() { PLAYERS.clear(); }
    private static final long MOMENT_LIFETIME = 6000L; // five Minecraft minutes
    private static final long REPEAT_GAP = 1600L;      // avoid echoing one action
    private static final int MAX_PLAYERS = 256, MAX_MOMENTS_PER_PLAYER = 16;
    private static final Map<UUID, PlayerMoments> PLAYERS = new HashMap<>();
    private static final class Moment {
        final String village, kind, thing;
        int count;
        long tick, lastSpoken = Long.MIN_VALUE;
        Moment(String village,String kind,String thing,long tick) {
            this.village=village;this.kind=kind;this.thing=thing;this.tick=tick;count=1;
        }
    }
    private static final class Witness {
        String dimension, village;
        int chunkX, chunkZ;
        long expires;
    }
    private static final class PlayerMoments {
        final LinkedHashMap<String,Moment> moments = new LinkedHashMap<>();
        Witness witness;
    }
    private static PlayerMoments moments(ServerPlayer player) {
        if(PLAYERS.size()>=MAX_PLAYERS&&!PLAYERS.containsKey(player.getUUID()))
            PLAYERS.remove(PLAYERS.keySet().iterator().next());
        return PLAYERS.computeIfAbsent(player.getUUID(),id->new PlayerMoments());
    }
    private static String witnessedVillage(ServerPlayer player,ServerLevel level,BlockPos pos) {
        PlayerMoments p=moments(player);
        long now=level.getGameTime();
        String dimension=level.dimension().location().toString();
        int cx=pos.getX()>>4,cz=pos.getZ()>>4;
        Witness w=p.witness;
        if(w!=null&&now<w.expires&&w.dimension.equals(dimension)
                &&w.chunkX==cx&&w.chunkZ==cz)return w.village;
        String village="";
        // This is checked only on real player actions, at most once every
        // three seconds per player/chunk; use loaded villagers only.
        List<Villager> nearby=level.getEntitiesOfClass(Villager.class,
            player.getBoundingBox().inflate(18.0),Villager::isAlive);
        for(Villager witness:nearby){
            if(witness.distanceToSqr(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5)>18.0*18.0)
                continue;
            if(!witness.hasLineOfSight(player))continue;
            village=WorldChronicle.villageIdForVillager(level,witness);
            break;
        }
        w=new Witness();w.dimension=dimension;w.chunkX=cx;w.chunkZ=cz;
        w.expires=now+60L;w.village=village;p.witness=w;
        return village;
    }
    static void observed(ServerPlayer player,ServerLevel level,BlockPos pos,String kind,String thing) {
        if(player.isSpectator())return;
        String village=witnessedVillage(player,level,pos);
        if(village.isBlank())return;
        PlayerMoments p=moments(player);
        long now=level.getGameTime();
        String id=village+'|'+kind+'|'+thing;
        Moment m=p.moments.get(id);
        if(m==null||now-m.tick>MOMENT_LIFETIME){
            p.moments.remove(id);
            m=new Moment(village,kind,thing,now);
            p.moments.put(id,m);
        }else{
            m.count=Math.min(9999,m.count+1);
            m.tick=now;
        }
        // The same player can build hundreds of blocks without an unbounded log.
        while(p.moments.size()>MAX_MOMENTS_PER_PLAYER)
            p.moments.remove(p.moments.keySet().iterator().next());
    }
    static String recentLine(ServerPlayer player,String village,boolean hostile,boolean unauthorized,long seed) {
        PlayerMoments p=PLAYERS.get(player.getUUID());
        if(p==null)return "";
        long now=player.level().getGameTime();
        List<Moment> choices=new ArrayList<>();
        for(Moment m:p.moments.values())
            if(m.village.equals(village)&&now>=m.tick&&now-m.tick<=MOMENT_LIFETIME
                &&(m.lastSpoken==Long.MIN_VALUE||now-m.lastSpoken>=REPEAT_GAP))
                choices.add(m);
        if(choices.isEmpty())return "";
        // Prefer the most recent actual activity, not an unrelated older story.
        choices.sort(Comparator.comparingLong((Moment m)->m.tick).reversed());
        Moment selected=choices.get((int)Math.floorMod(seed,Math.min(3,choices.size())));
        selected.lastSpoken=now;
        boolean suspicious=hostile || (unauthorized &&
            (selected.kind.equals("place")||selected.kind.equals("break")));
        return VillageMomentPhrases.action(selected.kind,selected.thing,selected.count,suspicious,seed);
    }
    static String inventoryLine(ServerPlayer player,long seed,boolean hostile) {
        // Scan at most the ordinary player inventory, only when conversation
        // actually occurs. Registered names cover vanilla and modded items.
        Map<Item,Integer> totals=new HashMap<>();
        Map<Item,ItemStack> examples=new HashMap<>();
        for(ItemStack stack:player.getInventory().items){
            if(stack.isEmpty())continue;
            totals.merge(stack.getItem(),stack.getCount(),Integer::sum);
            examples.putIfAbsent(stack.getItem(),stack);
        }
        List<Map.Entry<Item,Integer>> bulk=new ArrayList<>();
        for(var entry:totals.entrySet())if(entry.getValue()>=16)bulk.add(entry);
        bulk.sort(Comparator.comparingInt((Map.Entry<Item,Integer> e)->e.getValue()).reversed());
        ItemStack hand=player.getMainHandItem();
        ItemStack offhand=player.getOffhandItem();
        List<ItemStack> armor=new ArrayList<>();
        for(ItemStack piece:player.getInventory().armor)if(!piece.isEmpty())armor.add(piece);
        int topic=(int)Math.floorMod(seed>>>3,100L);
        if(!bulk.isEmpty()&&(topic<48||hand.isEmpty())){
            var entry=bulk.get((int)Math.floorMod(seed>>>17,Math.min(3,bulk.size())));
            return VillageMomentPhrases.carried(examples.get(entry.getKey()).getHoverName().getString(),
                entry.getValue(),seed);
        }
        if(!hand.isEmpty()&&topic<82){
            String path=BuiltInRegistries.ITEM.getKey(hand.getItem()).getPath().toLowerCase(Locale.ROOT);
            boolean weapon=path.contains("sword")||path.contains("blade")||path.contains("spear")
                ||path.contains("bow")||path.contains("axe")||path.contains("mace")
                ||path.contains("halberd")||path.contains("pike")||path.contains("trident")
                ||path.contains("staff")||path.contains("wand")||path.contains("gun")
                ||path.contains("dagger")||path.contains("hammer");
            return VillageMomentPhrases.equipment(weapon?"weapon":"item",
                hand.getHoverName().getString(),seed,hostile);
        }
        if(!armor.isEmpty()){
            ItemStack piece=armor.get((int)Math.floorMod(seed>>>11,armor.size()));
            return VillageMomentPhrases.equipment("armor",piece.getHoverName().getString(),seed,hostile);
        }
        if(!offhand.isEmpty())
            return VillageMomentPhrases.equipment("item",offhand.getHoverName().getString(),seed,hostile);
        if(!hand.isEmpty())
            return VillageMomentPhrases.equipment("item",hand.getHoverName().getString(),seed,hostile);
        if(!bulk.isEmpty()){
            var entry=bulk.get(0);
            return VillageMomentPhrases.carried(examples.get(entry.getKey()).getHoverName().getString(),
                entry.getValue(),seed);
        }
        return "";
    }
    @SubscribeEvent public void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if(event.isCanceled()||!(event.getLevel() instanceof ServerLevel level)
            ||!(event.getEntity() instanceof ServerPlayer player))return;
        observed(player,level,event.getPos(),"place",event.getPlacedBlock().getBlock().getName().getString());
    }
    @SubscribeEvent public void onBlockBroken(BlockEvent.BreakEvent event) {
        if(event.isCanceled()||!(event.getLevel() instanceof ServerLevel level)
            ||!(event.getPlayer() instanceof ServerPlayer player))return;
        observed(player,level,event.getPos(),"break",event.getState().getBlock().getName().getString());
    }
    @SubscribeEvent public void onDeath(LivingDeathEvent event) {
        if(!(event.getEntity().level() instanceof ServerLevel level))return;
        UUID killer=PersonalCombatDeeds.directKiller(event.getSource());
        if(killer==null)return;
        ServerPlayer player=level.getServer().getPlayerList().getPlayer(killer);
        if(player==null)return;
        if(event.getEntity() instanceof Villager){
            observed(player,level,event.getEntity().blockPosition(),"villager","villager");
            return;
        }
        // A modded creature's registered display name is used directly.
        Entity mob=event.getEntity();
        if(mob.getType().getCategory()==MobCategory.MONSTER)
            observed(player,level,mob.blockPosition(),"mob",mob.getType().getDescription().getString());
        else if(mob.getType().getCategory()==MobCategory.CREATURE)
            observed(player,level,mob.blockPosition(),"animal",mob.getType().getDescription().getString());
    }
    @SubscribeEvent public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PLAYERS.remove(event.getEntity().getUUID());
    }
}
