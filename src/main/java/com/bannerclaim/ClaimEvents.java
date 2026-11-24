package com.bannerclaim;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.ChatFormatting;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.item.Items;

public class ClaimEvents {
    static List<String> spyIntelligence(MinecraftServer server,String realm,SpyRules.Topic topic) {
        List<String> lines=new ArrayList<>();long balances=0;int holdings=0;
        for(Claim c:data(server.overworld()).claims) {
            if(!realm.equals(DiplomacyManager.kingdomForOwner(server,c.owner))
                &&(c.liege==null||!realm.equals(DiplomacyManager.kingdomForOwner(server,c.liege))))continue;
            holdings++;balances+=c.balance;
            if(topic==SpyRules.Topic.ECONOMY){
                lines.add(c.name+": stored holding treasury "+c.balance+" emeralds.");
                for(var output:c.resourceOutputs.entrySet())lines.add("  "+resourceDisplayName(output.getKey())+": "+output.getValue()+" per six-hour production cycle; stored "+c.resourceBalances.getOrDefault(output.getKey(),0L)+".");
            }else if(topic==SpyRules.Topic.POSITIONS)lines.add(c.name+": "+c.dimension+" at "+c.x+", "+c.z+"; "+c.sizeChunks+"x"+c.sizeChunks+" chunks.");
            else lines.add(c.name+": garrison "+(c.garrison?"enabled":"absent")+", configured troop types "+c.garrisonScrolls.stream().filter(s->!s.isEmpty()).count()+"; fortifications "+c.fortifications+"; bulwark "+c.bulwark+".");
        }
        lines.add(0,"Holdings and vassal holdings: "+holdings+(topic==SpyRules.Topic.ECONOMY?"; stored holding balances total "+balances+" emeralds. Player inventories are not a kingdom treasury.":"."));
        return lines;
    }

    static void clearSession() {
        SELECTED_CLAIM_SIZES.clear();TEST_MODE_PLAYERS.clear();NORMAL_TIMER_TEST_PLAYERS.clear();
        BORDER_WATCH_ALERTS.clear();LAST_ENTERED_CLAIM.clear();HELD_FLAG_MODES.clear();
        HELD_FLAG_TARGETS.clear();PENDING_CLAIMS.clear();PENDING_RENAMES.clear();PENDING_REMOVALS.clear();
        LOADED_GARRISONS.clear();
    }

    private static final String DATA_NAME = "bannerclaim_data";
    // Admin POIs have no player owner until vassalized; the sentinel keeps legacy owner checks safe.
    private static final UUID UNOWNED_ADMIN_UUID = new UUID(0L, 0L);
    // Legacy claims without a saved size retain their original 65x65-block radius.
    private static final int LEGACY_RADIUS = 32;
    private static final int[] CLAIM_SIZES = {3, 6, 9, 12};
    // Applies to newly founded player/NPC holdings. Existing claims keep their positions.
    static final int NEW_HOLDING_CLEARANCE_CHUNKS = 32;
    private static final int[] CLAIM_COSTS = {250, 1000, 2250, 4000};
    private static final long CLAIM_NAME_TIMEOUT_TICKS = 30L * 20L;
    private static final java.util.Map<UUID, Integer> SELECTED_CLAIM_SIZES = new java.util.HashMap<>();
    // Runtime-only developer switch: lets an operator test claim protection as if they were a non-owner.
    private static final Set<UUID> TEST_MODE_PLAYERS = new HashSet<>();
    // Subset of test-mode players who want production/default timers instead of accelerated testing timers.
    private static final Set<UUID> NORMAL_TIMER_TEST_PLAYERS = new HashSet<>();
    private static final java.util.Map<String, Long> BORDER_WATCH_ALERTS = new java.util.HashMap<>();
    private static final java.util.Map<UUID, String> LAST_ENTERED_CLAIM = new java.util.HashMap<>();
    // Selected mode for the next red siege banner the player places. Defaults to RAID.
    private static final java.util.Map<UUID, String> HELD_FLAG_MODES = new java.util.HashMap<>();
    private static final java.util.Map<UUID, Claim> HELD_FLAG_TARGETS = new java.util.HashMap<>();
    private static final int BORDER_VISIBILITY_DISTANCE = 12;
    private static final long SIEGE_COOLDOWN_MS = 6L * 60L * 60L * 1000L;
    private static final long TEST_SIEGE_COOLDOWN_MS = 10L * 1000L;
    private static final long PLAYER_SIEGE_COOLDOWN_MS = 6L * 60L * 60L * 1000L;
    private static final long INCOME_INTERVAL_MS = 6L * 60L * 60L * 1000L;
    private static final int MAX_STORED_INCOME_CYCLES = 4;
    private static final java.util.Map<UUID, PendingClaim> PENDING_CLAIMS = new java.util.HashMap<>();
    private static final java.util.Map<UUID, Claim> PENDING_RENAMES = new java.util.HashMap<>();
    private static final java.util.Map<UUID, Claim> PENDING_REMOVALS = new java.util.HashMap<>();
    private static final SavedData.Factory<ClaimData> FACTORY = new SavedData.Factory<>(ClaimData::new, ClaimData::load, null);

    private static ClaimData data(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    private static Item resolveItem(String id) {
        try {
            ResourceLocation key = ResourceLocation.parse(id);
            return BuiltInRegistries.ITEM.getOptional(key).orElse(Items.AIR);
        } catch (Exception ignored) { return Items.AIR; }
    }

    private static boolean isWhiteBanner(BlockState state) {
        return state.is(Blocks.WHITE_BANNER) || state.is(Blocks.WHITE_WALL_BANNER);
    }

    private static boolean isRedBanner(BlockState state) {
        return state.is(Blocks.RED_BANNER) || state.is(Blocks.RED_WALL_BANNER);
    }

    private static boolean canBypass(Player player) {
        return player instanceof ServerPlayer sp && sp.hasPermissions(2);
    }

    private static int selectedClaimSize(ServerPlayer player) {
        return SELECTED_CLAIM_SIZES.getOrDefault(player.getUUID(), 3);
    }

    private static int claimCost(int size) {
        return size == 3 ? 250 : size == 6 ? 1000 : size == 9 ? 2250 : 4000;
    }

    private static int claimRadius(Claim claim) {
        return claim.sizeChunks > 0 ? claim.sizeChunks * 8 : LEGACY_RADIUS;
    }

    private static int minChunkX(Claim claim) {
        return claim.sizeChunks > 0 ? (claim.x >> 4) - claim.sizeChunks / 2 : (claim.x - LEGACY_RADIUS) >> 4;
    }
    private static int maxChunkX(Claim claim) {
        return claim.sizeChunks > 0 ? minChunkX(claim) + claim.sizeChunks - 1 : (claim.x + LEGACY_RADIUS) >> 4;
    }
    private static int minChunkZ(Claim claim) {
        return claim.sizeChunks > 0 ? (claim.z >> 4) - claim.sizeChunks / 2 : (claim.z - LEGACY_RADIUS) >> 4;
    }
    private static int maxChunkZ(Claim claim) {
        return claim.sizeChunks > 0 ? minChunkZ(claim) + claim.sizeChunks - 1 : (claim.z + LEGACY_RADIUS) >> 4;
    }
    private static boolean claimContains(Claim claim, BlockPos pos) {
        if (claim.sizeChunks <= 0) {
            return Math.abs(pos.getX() - claim.x) <= LEGACY_RADIUS && Math.abs(pos.getZ() - claim.z) <= LEGACY_RADIUS;
        }
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        return cx >= minChunkX(claim) && cx <= maxChunkX(claim) && cz >= minChunkZ(claim) && cz <= maxChunkZ(claim);
    }

    private static Claim findClaim(ClaimData data, ServerLevel level, BlockPos pos) {
        String dimension = level.dimension().location().toString();
        for (Claim claim : data.claims) {
            if (claim.dimension.equals(dimension) && claimContains(claim, pos)) return claim;
        }
        return null;
    }

    /** The first Rift Step trial only permits wilderness, with no siege or owner bypass. */
    public static boolean permitsWildernessRiftStep(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ClaimData saved = data(level);
        if (findClaim(saved, level, pos) != null
                || foreignInfluence(level, player.getUUID(), pos.getX(), pos.getX(), pos.getZ(), pos.getZ(), false)) {
            return false;
        }
        String dimension = level.dimension().location().toString();
        for (Breach breach : saved.breaches) {
            if (!breach.resolved && breach.dimension.equals(dimension)
                    && breach.chunkX == (pos.getX() >> 4) && breach.chunkZ == (pos.getZ() >> 4)) return false;
        }
        return true;
    }

    /** Resolve a settlement's actual controlling claim, or the nearest holding
     * within a bounded neighbourhood. No chunks or entities are loaded. */
    static String claimKingdomNear(ServerLevel level,BlockPos pos,int maxDistance){
        Claim nearest=null;
        long best=(long)maxDistance*maxDistance+1L;
        String dimension=level.dimension().location().toString();
        for(Claim c:data(level).claims){
            if(c.adminPoi || !c.dimension.equals(dimension))continue;
            long dx=Math.max(0L,Math.abs((long)pos.getX()-c.x)-claimRadius(c));
            long dz=Math.max(0L,Math.abs((long)pos.getZ()-c.z)-claimRadius(c));
            long dist=dx*dx+dz*dz;
            if(dist<best){best=dist;nearest=c;if(dist==0)break;}
        }
        return nearest==null?"":DiplomacyManager.socialIdentity(level.getServer(),nearest.owner);
    }
    /** Village knowledge-region allegiance. Resolve real Realmforge first,
     * then NPC strategic holdings that may not have a physical banner yet.
     * This reads saved ownership only: no chunk loading, POI search or villager
     * state. A distant independent village is not assigned a made-up ruler. */
    static String villageAllegianceNear(ServerLevel level, BlockPos pos) {
        long best=Long.MAX_VALUE;
        String ruler="";
        String dimension=level.dimension().location().toString();
        for(Claim c:data(level).claims){
            if(c.adminPoi||!c.dimension.equals(dimension))continue;
            long dx=(long)pos.getX()-c.x;
            long dz=(long)pos.getZ()-c.z;
            int radius=HoldingInfrastructure.influenceRadius(c.infrastructure);
            long distance=dx*dx+dz*dz;
            if(distance<best&&distance<=(long)radius*radius){
                best=distance;
                ruler=DiplomacyManager.socialIdentity(level.getServer(),c.owner);
            }
        }
        for(NpcKingdomManager.Kingdom k:NpcKingdomManager.state(level.getServer()).kingdoms.values()){
            for(NpcKingdomManager.Territory t:k.territories){
                if(!t.claimed||!t.dimension.equals(dimension))continue;
                int radius=HoldingInfrastructure.influenceRadius(t.infrastructure);
                long dx=(long)pos.getX()-t.x;
                long dz=(long)pos.getZ()-t.z;
                long distance=dx*dx+dz*dz;
                if(distance<best&&distance<=(long)radius*radius){
                    best=distance;
                    ruler="npc:"+k.name.toLowerCase(java.util.Locale.ROOT);
                }
            }
        }
        return ruler;
    }

    /** Only emeralds stored at holdings; player inventories are not a shared treasury. */
    static long storedKingdomTreasury(MinecraftServer server,String kingdom){
        if(kingdom==null||kingdom.isBlank())return 0L;
        long amount=0;
        for(ServerLevel level:server.getAllLevels())for(Claim c:data(level).claims){
            if(!c.adminPoi && kingdom.equals(DiplomacyManager.kingdomForOwner(server,c.owner)))
                amount+=Math.max(0,c.balance);
        }
        return amount;
    }
    /** Compare player kingdom holdings without assuming a central player treasury. */
    static int countKingdomHoldings(MinecraftServer server,String kingdom){
        if(kingdom==null||kingdom.isBlank())return 0;
        int count=0;
        for(ServerLevel level:server.getAllLevels())for(Claim c:data(level).claims)
            if(!c.adminPoi && (kingdom.equals(DiplomacyManager.kingdomForOwner(server,c.owner))
                ||c.liege!=null&&kingdom.equals(DiplomacyManager.kingdomForOwner(server,c.liege))))count++;
        return count;
    }

    /** Check the entire Holding footprint, not only its white-banner core. */
    static boolean ownsHoldingAt(ServerPlayer player, String dimension, int x, int y, int z) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        if (id == null) return false;
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (level == null) return false;
        Claim claim = findClaim(data(level), level, new BlockPos(x, y, z));
        return claim != null && !claim.adminPoi && player.getUUID().equals(claim.owner);
    }

    /** Offline-safe regiment recovery reads saved claims, never a player entity
     * or a chunk. Friendly allies can provide secure rally territory. */
    static boolean isFriendlyRegimentTerritory(MinecraftServer server,UUID owner,
            String dimension,int x,int z){
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return false;
        Claim claim=findClaim(data(level),level,new BlockPos(x,64,z));
        return claim!=null&&!claim.adminPoi&&(owner.equals(claim.owner)
            ||DiplomacyManager.alliedOwners(server,owner,claim.owner));
    }
    /** A patrol must originate at the white banner of a Holding owned by the purchaser. */
    static boolean ownsPatrolOrigin(ServerPlayer player, String dimension, int x, int y, int z) {
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        ServerLevel level=player.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return false;
        Claim claim = findClaimByCore(data(level), dimension, x, y, z);
        return claim != null && !claim.adminPoi && player.getUUID().equals(claim.owner);
    }

    // Emerald blocks count as 16 emerald-equivalents toward claim founding costs.
    static int countEmeralds(ServerPlayer player) {
        int count = 0;
        for (net.minecraft.world.item.ItemStack stack : player.getInventory().items) {
            if (stack.is(Items.EMERALD)) count += stack.getCount();
            else if (stack.is(Items.EMERALD_BLOCK)) count += stack.getCount() * 16;
        }
        for (net.minecraft.world.item.ItemStack stack : player.getInventory().offhand) {
            if (stack.is(Items.EMERALD)) count += stack.getCount();
            else if (stack.is(Items.EMERALD_BLOCK)) count += stack.getCount() * 16;
        }
        return count;
    }

    static void consumeEmeralds(ServerPlayer player, int amount) {
        // Spend loose emeralds first, then blocks. If the final block is worth more than
        // the remaining cost, return the difference as loose emeralds.
        int looseToTake = amount;
        for (net.minecraft.world.item.ItemStack stack : player.getInventory().items) {
            if (looseToTake <= 0) break;
            if (!stack.is(Items.EMERALD)) continue;
            int take = Math.min(looseToTake, stack.getCount());
            stack.shrink(take);
            looseToTake -= take;
        }
        for (net.minecraft.world.item.ItemStack stack : player.getInventory().offhand) {
            if (looseToTake <= 0) break;
            if (!stack.is(Items.EMERALD)) continue;
            int take = Math.min(looseToTake, stack.getCount());
            stack.shrink(take);
            looseToTake -= take;
        }
        if (looseToTake <= 0) return;

        int blocksNeeded = (looseToTake + 15) / 16;
        int blocksToTake = blocksNeeded;
        for (net.minecraft.world.item.ItemStack stack : player.getInventory().items) {
            if (blocksToTake <= 0) break;
            if (!stack.is(Items.EMERALD_BLOCK)) continue;
            int take = Math.min(blocksToTake, stack.getCount());
            stack.shrink(take);
            blocksToTake -= take;
        }
        for (net.minecraft.world.item.ItemStack stack : player.getInventory().offhand) {
            if (blocksToTake <= 0) break;
            if (!stack.is(Items.EMERALD_BLOCK)) continue;
            int take = Math.min(blocksToTake, stack.getCount());
            stack.shrink(take);
            blocksToTake -= take;
        }

        int change = blocksNeeded * 16 - looseToTake;
        if (change > 0) {
            net.minecraft.world.item.ItemStack changeStack = new net.minecraft.world.item.ItemStack(Items.EMERALD, change);
            if (!player.getInventory().add(changeStack)) player.drop(changeStack, false);
        }
    }

    private static boolean chunkBreached(ClaimData data, ServerLevel level, Claim claim, BlockPos pos) {
        for (Breach breach : data.breaches) {
            if (breach.dimension.equals(claim.dimension)
                    && breach.claimX == claim.x && breach.claimY == claim.y && breach.claimZ == claim.z
                    && breach.chunkX == (pos.getX() >> 4) && breach.chunkZ == (pos.getZ() >> 4)
                    && breach.resolved) {
                return true;
            }
        }
        return false;
    }

    private static boolean isTestMode(Player player) {
        return player instanceof ServerPlayer sp && TEST_MODE_PLAYERS.contains(sp.getUUID());
    }

    private static boolean isFastTestMode(UUID playerId) {
        return TEST_MODE_PLAYERS.contains(playerId) && !NORMAL_TIMER_TEST_PLAYERS.contains(playerId);
    }

    public static boolean playerHasHoldings(MinecraftServer server, UUID player) {
        for(Claim c:data(server.overworld()).claims)if(!c.adminPoi && c.owner.equals(player))return true;
        return false;
    }
    public static boolean kingdomHasHoldings(MinecraftServer server, UUID player) {
        ClaimData d = data(server.overworld());
        for (Claim c : d.claims) if (!c.adminPoi && DiplomacyManager.ownsHolding(server,player,c.owner)) return true;
        return false;
    }
    private static boolean canBeginSiege(ServerLevel level, Player player) {
        if (isTestMode(player)) return true;
        if (!DiplomacyManager.hasKingdom(level.getServer(),player.getUUID())) {
            player.displayClientMessage(Component.literal("Create or join a kingdom in Ledger > Politics > Manage Kingdom before raiding."),true);return false;
        }
        if (!kingdomHasHoldings(level.getServer(),player.getUUID())) {
            player.displayClientMessage(Component.literal("Your kingdom needs at least one Holding before raiding."),true);return false;
        }
        return true;
    }
    private static boolean protectedFrom(ClaimData data, ServerLevel level, BlockPos pos, Player player) {
        boolean testMode = isTestMode(player);
        // Test mode deliberately overrides operator bypass and owner access for this player only.
        if (!testMode && canBypass(player)) return false;
        Claim claim = findClaim(data, level, pos);
        if (claim == null) return false;
        if (!testMode && DiplomacyManager.ownsHolding(level.getServer(),player.getUUID(),claim.owner)) return false;
        // Alliance permits ordinary building, but never core-banner management.
        if (!testMode && !isWhiteBanner(level.getBlockState(pos)) &&
                DiplomacyManager.allied(level.getServer(), player.getUUID(), claim.owner)) return false;
        return !chunkBreached(data, level, claim, pos);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("realmforgeledger")
                .then(Commands.literal("browser").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (LedgerWebBridge.offerDesktopLedger(player, ledgerSnapshotForWeb(player.serverLevel(), player))) return 1;
                    context.getSource().sendFailure(Component.literal("The desktop Ledger requires a local singleplayer world."));
                    return 0;
                })));
        // Player-facing fallback when the optional embedded Web Ledger is absent.
        event.getDispatcher().register(Commands.literal("realmforgeconquest")
            .requires(source->source.getEntity() instanceof ServerPlayer)
            .then(Commands.literal("annex").executes(ctx->{
                ServerPlayer player=ctx.getSource().getPlayerOrException();
                player.sendSystemMessage(Component.literal(resolvePendingPlayerConquest(player,"ANNEX")));return 1;
            }))
            .then(Commands.literal("sack").executes(ctx->{
                ServerPlayer player=ctx.getSource().getPlayerOrException();
                player.sendSystemMessage(Component.literal(resolvePendingPlayerConquest(player,"SACK")));return 1;
            }))
            .then(Commands.literal("raze").executes(ctx->{
                ServerPlayer player=ctx.getSource().getPlayerOrException();
                player.sendSystemMessage(Component.literal(resolvePendingPlayerConquest(player,"RAZE")));return 1;
            })));
        event.getDispatcher().register(Commands.literal("bannerclaim")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("admin").executes(context -> {NpcKingdomManager.openAdmin(context.getSource().getPlayerOrException());return 1;}))
                .then(Commands.literal("testmode")
                        .executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            UUID id = player.getUUID();
                            if (TEST_MODE_PLAYERS.remove(id)) {
                                NORMAL_TIMER_TEST_PLAYERS.remove(id);
                                context.getSource().sendSuccess(() -> Component.literal("Claim test mode OFF: normal owner and operator permissions restored."), false);
                            } else {
                                TEST_MODE_PLAYERS.add(id);
                                NORMAL_TIMER_TEST_PLAYERS.remove(id);
                                context.getSource().sendSuccess(() -> Component.literal("Fast claim test mode ON: owner/operator bypass disabled; test siege progress and cooldowns are accelerated. Use /bannerclaim testmode normal for default timers, or /bannerclaim testmode off to disable testing."), false);
                            }
                            return 1;
                        })
                        .then(Commands.literal("normal").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            UUID id = player.getUUID();
                            TEST_MODE_PLAYERS.add(id);
                            NORMAL_TIMER_TEST_PLAYERS.add(id);
                            context.getSource().sendSuccess(() -> Component.literal("Claim test mode ON with DEFAULT timers: owner/operator bypass disabled, but all siege and cooldown timers use normal durations. Use /bannerclaim testmode off to disable testing."), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            UUID id = player.getUUID();
                            TEST_MODE_PLAYERS.remove(id);
                            NORMAL_TIMER_TEST_PLAYERS.remove(id);
                            context.getSource().sendSuccess(() -> Component.literal("Claim test mode OFF: normal owner and operator permissions restored."), false);
                            return 1;
                        })))
                .then(Commands.literal("adminpoi")
                        .then(Commands.literal("create")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .then(Commands.argument("sizeChunks", IntegerArgumentType.integer(3, 12))
                                                .then(Commands.argument("item", ResourceLocationArgument.id())
                                                        .then(Commands.argument("amountPerCycle", IntegerArgumentType.integer(1, 64000))
                                                                .executes(context -> {
                                                                    ServerPlayer admin = context.getSource().getPlayerOrException();
                                                                    ServerLevel level = admin.serverLevel();
                                                                    String name = StringArgumentType.getString(context, "name");
                                                                    int size = IntegerArgumentType.getInteger(context, "sizeChunks");
                                                                    String itemId = ResourceLocationArgument.getId(context, "item").toString();
                                                                    int amount = IntegerArgumentType.getInteger(context, "amountPerCycle");
                                                                    if (size != 3 && size != 6 && size != 9 && size != 12) { context.getSource().sendFailure(Component.literal("Size must be 3, 6, 9, or 12 chunks.")); return 0; }
                                                                    Item resource = resolveItem(itemId);
                                                                    if (resource == Items.AIR) { context.getSource().sendFailure(Component.literal("Unknown item id: " + itemId)); return 0; }
                                                                    String canonicalId = BuiltInRegistries.ITEM.getKey(resource).toString();
                                                                    BlockPos pos = BlockPos.containing(admin.getX(), admin.getY(), admin.getZ());
                                                                    ClaimData d = data(level);
                                                                    if (findClaim(d, level, pos) != null) { context.getSource().sendFailure(Component.literal("This location is already inside a claim.")); return 0; }
                                                                    if (!level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos.below()).isSolid()) { context.getSource().sendFailure(Component.literal("Stand in an empty block directly above a solid block to create the POI core.")); return 0; }
                                                                    level.setBlockAndUpdate(pos, Blocks.WHITE_BANNER.defaultBlockState());
                                                                    Claim poi = new Claim(UNOWNED_ADMIN_UUID, level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ(), name);
                                                                    poi.sizeChunks = size; poi.adminPoi = true; poi.resourceOutputs.put(canonicalId, amount); poi.resourceBalances.put(canonicalId, 0L);
                                                                    d.claims.add(poi); d.setDirty();
                                                                    context.getSource().sendSuccess(() -> Component.literal("Created neutral, unowned Crown Holding '" + name + "' (" + size + "x" + size + " chunks), producing " + amount + " x " + canonicalId + " per 6-hour cycle once vassalized. Add more with /bannerclaim adminpoi addoutput <item> <amount> while standing inside it."), true);
                                                                    return 1;
                                                                }))))))
                        .then(Commands.literal("addoutput")
                                .then(Commands.argument("item", ResourceLocationArgument.id())
                                        .then(Commands.argument("amountPerCycle", IntegerArgumentType.integer(1, 64000))
                                                .executes(context -> setPoiOutput(context.getSource().getPlayerOrException(), ResourceLocationArgument.getId(context, "item").toString(), IntegerArgumentType.getInteger(context, "amountPerCycle"), false)))))
                        .then(Commands.literal("setoutput")
                                .then(Commands.argument("item", ResourceLocationArgument.id())
                                        .then(Commands.argument("amountPerCycle", IntegerArgumentType.integer(1, 64000))
                                                .executes(context -> setPoiOutput(context.getSource().getPlayerOrException(), ResourceLocationArgument.getId(context, "item").toString(), IntegerArgumentType.getInteger(context, "amountPerCycle"), true)))))
                        .then(Commands.literal("removeoutput")
                                .then(Commands.argument("item", ResourceLocationArgument.id())
                                        .executes(context -> {
                                            ServerPlayer admin = context.getSource().getPlayerOrException();
                                            Claim poi = findClaim(data(admin.serverLevel()), admin.serverLevel(), admin.blockPosition());
                                            if (poi == null || !poi.adminPoi) { context.getSource().sendFailure(Component.literal("You must stand inside an admin POI.")); return 0; }
                                            Item resource = resolveItem(ResourceLocationArgument.getId(context, "item").toString());
                                            if (resource == Items.AIR) { context.getSource().sendFailure(Component.literal("Unknown item id.")); return 0; }
                                            String itemId = BuiltInRegistries.ITEM.getKey(resource).toString();
                                            if (poi.resourceOutputs.remove(itemId) == null) { context.getSource().sendFailure(Component.literal("That resource is not configured for this POI.")); return 0; }
                                            poi.resourceBalances.remove(itemId); data(admin.serverLevel()).setDirty();
                                            context.getSource().sendSuccess(() -> Component.literal("Removed " + itemId + " from POI '" + poi.name + "'."), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("listoutput")
                                .executes(context -> {
                                    ServerPlayer admin = context.getSource().getPlayerOrException();
                                    Claim poi = findClaim(data(admin.serverLevel()), admin.serverLevel(), admin.blockPosition());
                                    if (poi == null || !poi.adminPoi) { context.getSource().sendFailure(Component.literal("You must stand inside an admin POI.")); return 0; }
                                    context.getSource().sendSuccess(() -> Component.literal("POI '" + poi.name + "' resources per 6-hour cycle: " + (poi.resourceOutputs.isEmpty() ? "none configured" : poi.resourceOutputs.entrySet().stream().map(e -> e.getValue() + " x " + e.getKey()).reduce((a,b) -> a + ", " + b).orElse("none"))), false);
                                    return 1;
                                })))
                .then(Commands.literal("teleport")
                        .then(Commands.argument("claimName", StringArgumentType.greedyString())
                                .executes(context -> {
                                    ServerPlayer admin = context.getSource().getPlayerOrException();
                                    String requestedName = StringArgumentType.getString(context, "claimName").trim();
                                    ClaimData claimData = data(admin.serverLevel());
                                    Claim target = claimData.claims.stream().filter(c -> c.name.equalsIgnoreCase(requestedName)).findFirst().orElse(null);
                                    if (target == null) {
                                        context.getSource().sendFailure(Component.literal("No claim or POI named '" + requestedName + "' was found."));
                                        return 0;
                                    }
                                    ServerLevel targetLevel = null;
                                    for (ServerLevel candidate : admin.getServer().getAllLevels()) {
                                        if (candidate.dimension().location().toString().equals(target.dimension)) { targetLevel = candidate; break; }
                                    }
                                    if (targetLevel == null) {
                                        context.getSource().sendFailure(Component.literal("The dimension for '" + target.name + "' is not available."));
                                        return 0;
                                    }
                                    admin.teleportTo(targetLevel, target.x + 0.5, target.y + 1.0, target.z + 0.5, admin.getYRot(), admin.getXRot());
                                    context.getSource().sendSuccess(() -> Component.literal("Teleported to '" + target.name + "' at " + target.dimension + " X " + target.x + ", Y " + target.y + ", Z " + target.z + "."), false);
                                    return 1;
                                })))
                .then(Commands.literal("resetcooldown")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> {
                                    ServerPlayer target = EntityArgument.getPlayer(context, "player");
                                    ClaimData claimData = data(target.serverLevel());
                                    Long removed = claimData.siegeAttackerCooldowns.remove(target.getUUID());
                                    if (removed != null) {
                                        claimData.setDirty();
                                        context.getSource().sendSuccess(() -> Component.literal("Reset the raid/rebellion cooldown for " + target.getGameProfile().getName() + ". They can start another siege immediately."), true);
                                        target.displayClientMessage(Component.literal("Your raid/rebellion cooldown has been reset by an operator."), false);
                                    } else {
                                        context.getSource().sendSuccess(() -> Component.literal(target.getGameProfile().getName() + " has no active raid/rebellion cooldown."), false);
                                    }
                                    return 1;
                                }))
                        .then(Commands.literal("claim")
                                .then(Commands.argument("claimName", StringArgumentType.greedyString())
                                        .requires(source -> source.hasPermission(2))
                                        .executes(context -> {
                                            ClaimData claimData = data(context.getSource().getServer().overworld());
                                            String requestedName = StringArgumentType.getString(context, "claimName").trim();
                                            Claim target = claimData.claims.stream().filter(c -> c.name.equalsIgnoreCase(requestedName)).findFirst().orElse(null);
                                            if (target == null) { context.getSource().sendFailure(Component.literal("No claim named '" + requestedName + "' was found.")); return 0; }
                                            if (target.siegeCooldownUntilMillis <= 0L) { context.getSource().sendSuccess(() -> Component.literal("Claim '" + target.name + "' has no active siege-protection cooldown."), false); return 1; }
                                            target.siegeCooldownUntilMillis = 0L;
                                            claimData.setDirty();
                                            context.getSource().sendSuccess(() -> Component.literal("Reset the siege-protection cooldown for claim '" + target.name + "'. It can be besieged immediately."), true);
                                            return 1;
                                        }))))
                .then(Commands.literal("endsiege")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("claimName", StringArgumentType.greedyString())
                                .executes(context -> {
                                    ClaimData claimData = data(context.getSource().getServer().overworld());
                                    String requestedName = StringArgumentType.getString(context, "claimName").trim();
                                    Claim target = claimData.claims.stream().filter(c -> c.name.equalsIgnoreCase(requestedName)).findFirst().orElse(null);
                                    if (target == null) { context.getSource().sendFailure(Component.literal("No claim named '" + requestedName + "' was found.")); return 0; }
                                    int removed = endSiegeForClaim(claimData, context.getSource().getServer(), target);
                                    claimData.setDirty();
                                    if (removed == 0) { context.getSource().sendSuccess(() -> Component.literal("No active siege flags were found for claim '" + target.name + "'."), false); return 1; }
                                    context.getSource().sendSuccess(() -> Component.literal("Ended the siege at claim '" + target.name + "' and removed " + removed + " red siege flag(s) and their progress meter(s)."), true);
                                    return 1;
                                }))));
    }

    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Player player)) return;
        ClaimData data = data(level);
        BlockPos pos = event.getPos();
        BlockState placed = event.getPlacedBlock();

        // White banners remain legal decorations. They do NOT create holdings.
        // Only completing a Ledger construction project or using the operator
        // instant command registers a new claim. Normal protection still applies.

        Claim claim = findClaim(data, level, pos);
        // In test mode, allow the tester to act as a mock attacker against their own claim.
        if (isRedBanner(placed) && claim != null
                && (!claim.owner.equals(player.getUUID()) || isTestMode(player))
                && (!canBypass(player) || isTestMode(player) || claim.adminPoi)) {
            if (!canBeginSiege(level,player)) {event.setCanceled(true);return;}
            if(!PatrolManager.hasOrganizedSiegeRegiment(level.getServer(),player.getUUID(),
                level.dimension().location().toString(),pos.getX(),pos.getZ())){
                event.setCanceled(true);
                player.displayClientMessage(Component.literal("Your regiments are Disorganized and cannot support a holding assault. Reorganize first."),true);
                return;
            }
            if (!claim.bulwark && !claim.adminPoi && data.claims.stream().anyMatch(other ->
                    other.bulwark && other.liege == null && other.owner.equals(claim.owner)
                    && !other.adminPoi)) {
                event.setCanceled(true);
                player.displayClientMessage(Component.literal("This kingdom is protected by an undefeated Bulwark. Raid its Bulwarks first."), true);
                return;
            }
            long cooldownRemaining = claim.siegeCooldownUntilMillis - System.currentTimeMillis();
            if (cooldownRemaining > 0) {
                long seconds = (cooldownRemaining + 999L) / 1000L;
                long minutes = seconds / 60L;
                long remainingSeconds = seconds % 60L;
                String timeLeft = minutes > 0 ? minutes + "m " + remainingSeconds + "s" : seconds + "s";
                event.setCanceled(true);
                player.displayClientMessage(Component.literal("This claim is protected from new sieges for another " + timeLeft + "."), true);
                return;
            }
            if(isNpcClaimOwner(level.getServer(),claim.owner)
                &&!NpcKingdomManager.playerConquestEligible(level.getServer(),
                    player.getUUID(),claim.dimension,claim.x,claim.y,claim.z)){
                event.setCanceled(true);
                player.displayClientMessage(Component.literal(
                    "This NPC capital is protected. Player Annex / Sack / Raze currently applies to noncapital holdings only."),true);
                return;
            }
            // The six-hour attacker cooldown applies between completed/repelled sieges, not between flags in one ongoing siege.
            long playerCooldownRemaining = data.siegeAttackerCooldowns.getOrDefault(player.getUUID(), 0L) - System.currentTimeMillis();
            if (!isFastTestMode(player.getUUID()) && playerCooldownRemaining > 0) {
                event.setCanceled(true);
                player.displayClientMessage(Component.literal("You must wait " + formatDuration(playerCooldownRemaining) + " before starting another raid or rebellion."), true);
                return;
            }
            // The owner of the claim being targeted must be online when the siege is initiated.
            if (!claim.adminPoi && !isNpcClaimOwner(level.getServer(), claim.owner) && !isTestMode(player) && level.getServer().getPlayerList().getPlayer(claim.owner) == null) {
                event.setCanceled(true);
                player.displayClientMessage(Component.literal("You cannot raid or rebel against this claim while its owner is offline."), true);
                return;
            }
            int cx = pos.getX() >> 4;
            int cz = pos.getZ() >> 4;
            // Only one unresolved siege flag may be active in a claim at a time.
            // Attackers must secure the current chunk or have the flag repelled before advancing.
            for (Breach active : data.breaches) {
                if (active.dimension.equals(claim.dimension)
                        && active.claimX == claim.x && active.claimY == claim.y && active.claimZ == claim.z
                        && !active.resolved) {
                    event.setCanceled(true);
                    player.displayClientMessage(Component.literal("There is already an active siege flag in this claim. Wait until that chunk is secured or the siege is repelled before placing another flag."), true);
                    return;
                }
            }
            for (Breach b : data.breaches) {
                if (b.dimension.equals(claim.dimension) && b.claimX == claim.x && b.claimY == claim.y && b.claimZ == claim.z && b.chunkX == cx && b.chunkZ == cz) {
                    event.setCanceled(true);
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal("This chunk already has a breach banner."), true);
                    return;
                }
            }
            if (!isEdgeChunk(claim, cx, cz) && !hasConnectedBreach(data, level, claim, cx, cz)) {
                event.setCanceled(true);
                player.displayClientMessage(Component.literal("Sieges must begin on an edge chunk and advance through connected breached chunks."), true);
                return;
            }
            boolean campaignAlreadyStarted = data.breaches.stream().anyMatch(existing ->
                    existing.dimension.equals(claim.dimension)
                            && existing.claimX == claim.x && existing.claimY == claim.y && existing.claimZ == claim.z);
            Breach breach = new Breach(claim.dimension, claim.x, claim.y, claim.z, cx, cz, pos.getX(), pos.getY(), pos.getZ(), level.getGameTime(), player.getUUID());
            breach.mode = HELD_FLAG_MODES.getOrDefault(player.getUUID(), "RAID");
            if (breach.mode.equals("REBEL")) {
                if (!isEdgeChunk(claim, cx, cz)) {
                    event.setCanceled(true);
                    player.displayClientMessage(Component.literal("Rebellions must be established on a border chunk; they cannot advance inward."), true);
                    return;
                }
                breach.targetClaim = HELD_FLAG_TARGETS.getOrDefault(player.getUUID(), firstVassalClaim(data, player.getUUID()));
            }
            data.breaches.add(breach);
            // A new hostile campaign creates one diplomatic grievance, not
            // one per siege flag/chunk. Rebellions against one's own liege
            // remain governed by their existing intrigue mechanics.
            if(!campaignAlreadyStarted && "RAID".equals(breach.mode) && !isTestMode(player))
                DiplomacyManager.recordHostileAction(level.getServer(),player.getUUID(),
                    DiplomacyManager.socialIdentity(level.getServer(),claim.owner),-8);
            if (claim.garrison && "RAID".equals(breach.mode) && !activeIntrigue(data.bribes, claim, player.getUUID(), level.getServer())) spawnGarrison(level, breach, claim);
            if ("REBEL".equals(breach.mode) && activeIntrigue(data.unrest, claim, player.getUUID(), level.getServer())) {
                spawnRebelMilitia(level, breach, player.getUUID());
                data.unrest.remove(intrigueKey(claim));
            }
            data.setDirty();
            String modeMessage = "Siege zone established in " + breach.mode + " mode";
            if (breach.mode.equals("REBEL")) modeMessage += breach.targetClaim == null ? " (no vassalized claim available to liberate)" : " — liberating " + breach.targetClaim.name;
            player.displayClientMessage(Component.literal(modeMessage + ". Hold the area to build control to " + (Integer.toString(siegeThreshold(claim))) + "%; defenders can break the flag at 0%."), true);
            // Announce the start of a campaign once, not again for every secured chunk it advances through.
            if (!campaignAlreadyStarted) {
                String attackerName = player.getGameProfile().getName();
                if (breach.mode.equals("REBEL")) {
                    String targetName = breach.targetClaim == null ? "a vassal" : breach.targetClaim.name;
                    broadcastAnnouncement(level.getServer(), "Rebellion started: ",
                            targetName + " has rebelled against " + claim.name + ".");
                } else {
                    broadcastAnnouncement(level.getServer(), "Raid started: ",
                            attackerName + " has begun raiding " + claim.name + "!");
                }
            }
            return;
        }

        if (protectedFrom(data, level, pos, player)||wildernessBuildDenied(data,level,pos,player)) event.setCanceled(true);
    }

    private static int setPoiOutput(ServerPlayer admin, String requestedItem, int amount, boolean replaceExisting) {
        ServerLevel level = admin.serverLevel();
        Claim poi = findClaim(data(level), level, admin.blockPosition());
        if (poi == null || !poi.adminPoi) { admin.displayClientMessage(Component.literal("You must stand inside an admin POI."), false); return 0; }
        Item resource = resolveItem(requestedItem);
        if (resource == Items.AIR) { admin.displayClientMessage(Component.literal("Unknown item id: " + requestedItem), false); return 0; }
        String itemId = BuiltInRegistries.ITEM.getKey(resource).toString();
        boolean existed = poi.resourceOutputs.containsKey(itemId);
        poi.resourceOutputs.put(itemId, amount);
        poi.resourceBalances.putIfAbsent(itemId, 0L);
        data(level).setDirty();
        String action = replaceExisting && existed ? "Updated" : (existed ? "Updated" : "Added");
        admin.displayClientMessage(Component.literal(action + " POI '" + poi.name + "' output: " + amount + " x " + itemId + " per 6-hour cycle. Use /bannerclaim adminpoi listoutput to view all outputs."), false);
        return 1;
    }

    private static String formatDuration(long millis) {
        long seconds = Math.max(0L, (millis + 999L) / 1000L);
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long remainingSeconds = seconds % 60L;
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + remainingSeconds + "s";
        return remainingSeconds + "s";
    }

    public static void travelFromLedger(ServerPlayer player, LedgerTravelPayload request) {
        if (!player.getMainHandItem().is(LedgerItems.LEDGER.get()) && !player.getOffhandItem().is(LedgerItems.LEDGER.get())) return;
        Claim target = null;
        for (Claim c : data(player.serverLevel()).claims) {
            if ((c.owner.equals(player.getUUID()) && !c.adminPoi || c.adminPoi && player.getUUID().equals(c.liege)) && c.dimension.equals(request.dimension())
                    && c.x == request.x() && c.y == request.y() && c.z == request.z()) { target = c; break; }
        }
        if (target == null) return;
        for (ServerLevel level : player.getServer().getAllLevels()) {
            if (level.dimension().location().toString().equals(target.dimension)) {
                // Travel to the stored white claim banner, not the terrain heightmap.
                player.teleportTo(level, target.x + 0.5, target.y + 1.0, target.z + 0.5, player.getYRot(), player.getXRot());
                return;
            }
        }
    }

    public static void collectLedgerFromGui(ServerPlayer player, LedgerCollectPayload request) {
        if (!player.getMainHandItem().is(LedgerItems.LEDGER.get()) && !player.getOffhandItem().is(LedgerItems.LEDGER.get())) return;
        collectLedger(player.serverLevel(), player, request);
        openLedger(player.serverLevel(), player);
    }

    // Ledger-only formatting. Keep full resource IDs in saved data and network map records.
    private static String resourceDisplayName(String id) {
        String path = id.substring(id.lastIndexOf(':') + 1).replace('_', ' ').replace('-', ' ');
        if (path.isBlank()) return id;
        StringBuilder result = new StringBuilder();
        for (String word : path.split(" +")) {
            if (word.isEmpty()) continue;
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(word.charAt(0)));
            if (word.length() > 1) result.append(word.substring(1));
        }
        return result.toString();
    }

    public static void openLedger(ServerLevel level, ServerPlayer player) {
        DiplomacyManager.send(player);
        LedgerPayload payload = ledgerSnapshotForWeb(level, player);
        // The Web Ledger is the sole supported Ledger interface.
        if (!LedgerWebBridge.tryOpen(player, payload))
            player.sendSystemMessage(Component.literal("The Web Ledger could not open. Check the WebGUI installation and game log."));
    }

    public static boolean openMoonLedger(ServerPlayer player) {
        return LedgerWebBridge.tryOpen(player, ledgerSnapshotForWeb(player.serverLevel(), player), "lycanthrope");
    }

    public static boolean openOssuary(ServerPlayer player) {
        return LedgerWebBridge.tryOpen(player, ledgerSnapshotForWeb(player.serverLevel(), player), "lich");
    }

    public static boolean openDragonCodex(ServerPlayer player) {
        return LedgerWebBridge.tryOpen(player, ledgerSnapshotForWeb(player.serverLevel(), player), "dragonborn");
    }

    public static boolean openPlaneswalkerCodex(ServerPlayer player) {
        return LedgerWebBridge.tryOpen(player, ledgerSnapshotForWeb(player.serverLevel(), player), "planeswalker");
    }

    /** Shared server-authoritative snapshot for both native and embedded Ledger views. */
    static LedgerPayload ledgerSnapshotForWeb(ServerLevel level, ServerPlayer player) {
        ClaimData saved = data(level);
        long now = System.currentTimeMillis();
        List<LedgerPayload.Entry> entries = new ArrayList<>();
        for (Claim c : saved.claims) {
            accrueIncome(level, data(level), c);
            boolean personallyOwned = !c.adminPoi && DiplomacyManager.ownsHolding(level.getServer(),player.getUUID(),c.owner);
            boolean myVassal = player.getUUID().equals(c.liege);
            boolean mine = personallyOwned || myVassal;
            boolean travelAllowed = personallyOwned || (c.adminPoi && myVassal);
            boolean treasury = (c.liege == null ? c.owner : c.liege).equals(player.getUUID());
            boolean canSeeMoney = mine || treasury;
            String outputs = c.resourceOutputs.entrySet().stream()
                .map(e -> e.getValue() + " " + resourceDisplayName(e.getKey())).reduce((a,b) -> a + ", " + b).orElse("None");
            String stored = canSeeMoney ? c.resourceBalances.entrySet().stream()
                .map(e -> e.getValue() + " " + resourceDisplayName(e.getKey())).reduce((a,b) -> a + ", " + b).orElse("None") : "Private";
            String siege = "Peaceful";
            for (Breach b : saved.breaches) {
                if (b.dimension.equals(c.dimension) && b.claimX == c.x && b.claimY == c.y && b.claimZ == c.z) {
                    siege = b.resolved ? "Breached" : "Under siege (" + b.progress + "%)";
                    if (!b.resolved) break;
                }
            }
            entries.add(new LedgerPayload.Entry(npcHoldingDisplayName(level.getServer(),c),
                c.adminPoi && UNOWNED_ADMIN_UUID.equals(c.owner) ? "The Crown" : claimOwnerName(level.getServer(), c.owner),
                c.liege == null ? "Independent" : playerName(level.getServer(), c.liege),
                c.dimension, outputs, stored, siege, c.x, c.y, c.z, c.sizeChunks,
                canSeeMoney ? c.balance : -1, Math.max(0, c.siegeCooldownUntilMillis - now),
                c.adminPoi, mine, treasury, travelAllowed, c.garrison, c.fortifications, c.administration, c.bulwark, String.join(",", c.extraUpgrades),
                c.adminPoi?"":c.infrastructure.serialize(),mine?c.infrastructureGrowth:-1,
                c.adminPoi?0:c.infrastructure.slotsAvailable(c.sizeChunks),
                DiplomacyManager.kingdomForOwner(level.getServer(), c.owner),
                mine && c.garrison && (!c.garrisonConfigured || c.garrisonScrolls.stream().anyMatch(s -> !s.isEmpty())) ? 5 : 0,
                c.garrison && c.owner.equals(player.getUUID())));
        }
        saved.setDirty();
        return new LedgerPayload(entries,
            INCOME_INTERVAL_MS - Math.floorMod(now, INCOME_INTERVAL_MS));
    }

    /** Same validation and collection logic, but do not reopen a browser during a POST. */
    static void collectLedgerForWeb(ServerPlayer player, LedgerCollectPayload request) {
        if (!player.getMainHandItem().is(LedgerItems.LEDGER.get())
                && !player.getOffhandItem().is(LedgerItems.LEDGER.get())) return;
        collectLedger(player.serverLevel(), player, request);
    }

    private static void useClaimLedger(ServerLevel level, ServerPlayer player) {
        if (player.isShiftKeyDown()) collectLedger(level, player, LedgerCollectPayload.all());
        else openLedger(level, player);
    }

    private static void collectLedger(ServerLevel level, ServerPlayer player, LedgerCollectPayload request) {
        ClaimData claimData = data(level);
        {
            long amount = 0;
            java.util.Map<String, Long> collected = new java.util.LinkedHashMap<>();
            for (Claim c : claimData.claims) {
                accrueIncome(level, data(level), c);
                UUID beneficiary = c.liege == null ? c.owner : c.liege;
                if (!beneficiary.equals(player.getUUID())) continue;
                if (!request.dimension().isEmpty() && !(c.dimension.equals(request.dimension())
                        && c.x == request.x() && c.y == request.y() && c.z == request.z())) continue;
                if (c.adminPoi) {
                    for (var resourceEntry : c.resourceBalances.entrySet()) {
                        if (resourceEntry.getValue() > 0) {
                            collected.merge(resourceEntry.getKey(), resourceEntry.getValue(), Long::sum);
                            resourceEntry.setValue(0L);
                        }
                    }
                } else if (c.balance > 0) {
                    collected.merge("minecraft:emerald", c.balance, Long::sum);
                    c.balance = 0;
                }
            }
            if (!collected.isEmpty()) {
                for (var entry : collected.entrySet()) {
                    Item resource = resolveItem(entry.getKey());
                    long remaining = entry.getValue();
                    while (remaining > 0) {
                        int give = (int)Math.min((long)resource.getDefaultMaxStackSize(), remaining);
                        ItemStack stack = new ItemStack(resource, give);
                        if (!player.getInventory().add(stack)) player.drop(stack, false);
                        remaining -= give;
                    }
                }
                String summary = collected.entrySet().stream().map(e -> e.getValue() + " " + e.getKey()).reduce((a,b) -> a + ", " + b).orElse("");
                player.displayClientMessage(Component.literal("Collected resources: " + summary + "."), false);
            } else {
                player.displayClientMessage(Component.literal("No resources are currently available to collect."), false);
            }
            claimData.setDirty();
        }
    }

    private static boolean isEdgeChunk(Claim claim, int cx, int cz) {
        return cx == minChunkX(claim) || cx == maxChunkX(claim) || cz == minChunkZ(claim) || cz == maxChunkZ(claim);
    }

    private static boolean hasConnectedBreach(ClaimData data, ServerLevel level, Claim claim, int cx, int cz) {
        for (Breach b : data.breaches) {
            if (b.dimension.equals(claim.dimension) && b.claimX == claim.x && b.claimY == claim.y && b.claimZ == claim.z
                    && Math.abs(b.chunkX - cx) + Math.abs(b.chunkZ - cz) == 1 && b.resolved) return true;
        }
        return false;
    }

    @SubscribeEvent
    public void onClaimNameChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        PendingClaim pending = PENDING_CLAIMS.get(player.getUUID());
        Claim renameTarget = PENDING_RENAMES.get(player.getUUID());
        Claim removalTarget = PENDING_REMOVALS.get(player.getUUID());
        if (pending == null && renameTarget == null && removalTarget == null) return;
        String name = event.getRawText().trim();
        event.setCanceled(true);
        if (name.equalsIgnoreCase("cancel")) {
            PENDING_CLAIMS.remove(player.getUUID()); PENDING_RENAMES.remove(player.getUUID()); PENDING_REMOVALS.remove(player.getUUID());
            player.displayClientMessage(Component.literal("Cancelled. No claim changes were made."), false);
            return;
        }
        if (removalTarget != null) {
            if (!name.equalsIgnoreCase("remove")) {
                player.displayClientMessage(Component.literal("To permanently remove claim '" + removalTarget.name + "', type remove. Type cancel to keep it."), false);
                return;
            }
            ServerLevel removalLevel = player.serverLevel();
            String dimension = removalLevel.dimension().location().toString();
            if (!(removalTarget.owner.equals(player.getUUID()) || (isTestMode(player) && player.hasPermissions(2))) || !removalTarget.dimension.equals(dimension)) {
                PENDING_REMOVALS.remove(player.getUUID());
                player.displayClientMessage(Component.literal("Claim removal cancelled: only the owner can remove their claim, and you must remain in the same dimension."), false);
                return;
            }
            ClaimData removalData = data(removalLevel);
            BlockPos corePos = new BlockPos(removalTarget.x, removalTarget.y, removalTarget.z);
            if (!removalData.claims.remove(removalTarget)) {
                PENDING_REMOVALS.remove(player.getUUID());
                player.displayClientMessage(Component.literal("That claim no longer exists."), false);
                return;
            }
            for (Iterator<Breach> it = removalData.breaches.iterator(); it.hasNext();) {
                Breach breach = it.next();
                if (breach.dimension.equals(removalTarget.dimension) && breach.claimX == removalTarget.x && breach.claimY == removalTarget.y && breach.claimZ == removalTarget.z) {
                    removeSiegeDisplay(removalLevel, breach);
                    it.remove();
                }
            }
            if (removalLevel.getBlockState(corePos).is(Blocks.WHITE_BANNER) || removalLevel.getBlockState(corePos).is(Blocks.WHITE_WALL_BANNER)) {
                removalLevel.setBlock(corePos, Blocks.AIR.defaultBlockState(), 3);
            }
            NpcKingdomManager.markHoldingRemoved(removalLevel.getServer(), removalTarget.dimension, removalTarget.x, removalTarget.y, removalTarget.z);
            removalData.setDirty();
            PENDING_REMOVALS.remove(player.getUUID());
            player.displayClientMessage(Component.literal("Claim '" + removalTarget.name + "' removed."), false);
            return;
        }
        if (name.isBlank() || name.length() > 32 || name.codePoints().anyMatch(Character::isISOControl)) {
            player.displayClientMessage(Component.literal("Enter a claim name of 1–32 characters, or type cancel."), false);
            return;
        }
        ServerLevel level = player.serverLevel();
        ClaimData data = data(level);
        if (pending != null && !pending.dimension.equals(level.dimension().location().toString())) {
            PENDING_CLAIMS.remove(player.getUUID());
            player.displayClientMessage(Component.literal("You changed dimensions. No claim was created."), false);
            return;
        }
        if (renameTarget != null) {
            if (!renameTarget.owner.equals(player.getUUID()) && !canBypass(player)) {
                PENDING_RENAMES.remove(player.getUUID());
                player.displayClientMessage(Component.literal("Only the claim owner can rename this claim."), false);
                return;
            }
            for (Claim c : data.claims) if (c != renameTarget && c.owner.equals(renameTarget.owner) && c.name.equalsIgnoreCase(name)) {
                player.displayClientMessage(Component.literal("You already own a claim named '" + name + "'. Choose another name."), false); return;
            }
            renameTarget.name = name; data.setDirty(); PENDING_RENAMES.remove(player.getUUID());
            player.displayClientMessage(Component.literal("Claim renamed to " + name + "."), false); return;
        }
        for (Claim c : data.claims) {
            if (c.owner.equals(player.getUUID()) && c.name.equalsIgnoreCase(name)) {
                player.displayClientMessage(Component.literal("You already own a claim named '" + name + "'. Choose another name."), false);
                return;
            }
        }
        BlockPos pos = pending.pos;
        player.displayClientMessage(Component.literal("White-banner founding has moved to Kingdom Ledger > Holdings."),false);
        PENDING_CLAIMS.remove(player.getUUID());
        return;
    }

    /** NPC kingdoms use real Realmforge ownership, never a fake online player. */
    static UUID npcOwnerId(String kingdomName) {
        return UUID.nameUUIDFromBytes(("bannerclaim:npc:" + kingdomName.toLowerCase(java.util.Locale.ROOT)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Create a persistent NPC-owned Holding only in already loaded terrain. */
    static String createNpcHolding(ServerLevel level, BlockPos pos, String kingdomName, String holdingName, int size) {
        if (size != 3 && size != 6 && size != 9 && size != 12) return "Invalid Holding size";
        if (!level.hasChunkAt(pos)) return "Target chunk is not loaded";
        ClaimData d = data(level);
        if (overlapsAnotherClaim(d, level, pos, size)) return "Holding must be at least 32 clear chunks from existing claims";
        if (!foundingInfluenceClear(level,npcOwnerId(kingdomName),pos.getX(),pos.getZ(),size)) return "Foreign holding influence";
        if (!level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos.below()).isSolid()) return "Core requires air above a solid block";
        if (!level.setBlockAndUpdate(pos, Blocks.WHITE_BANNER.defaultBlockState())) return "Could not place white banner";
        Claim claim = new Claim(npcOwnerId(kingdomName), level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ(), holdingName);
        claim.sizeChunks = size;
        d.claims.add(claim);
        d.setDirty();
        return null;
    }

    /** Persist NPC protection without loading or generating terrain. The physical banner is deferred. */
    static boolean registerNpcHolding(MinecraftServer server, String dimension, int x, int z,
                                      String kingdom, String holding, int size) {
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null || !npcLocationSeparated(server,dimension,x,z,size)
            || !foundingInfluenceClear(level,npcOwnerId(kingdom),x,z,size))return false;
        ClaimData d=data(level);
        Claim claim=new Claim(npcOwnerId(kingdom),dimension,x,0,z,holding);
        claim.sizeChunks=size;
        d.claims.add(claim);
        d.setDirty();
        return true;
    }

    /** Build protected player claims only when a Ledger project completes or an operator
     * instantly establishes one. There is no white-banner placement path here. */
    static boolean playerHoldingNameTaken(MinecraftServer server,UUID owner,String holding){
        for(Claim c:data(server.overworld()).claims)if(!c.adminPoi
            &&c.name.equalsIgnoreCase(holding)&&DiplomacyManager.ownsHolding(server,owner,c.owner))return true;
        return false;
    }
    static boolean registerPlayerHolding(MinecraftServer server,UUID owner,String dimension,int x,int z,String holding,int size){
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null || !DiplomacyManager.hasKingdom(server,owner))return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null||!npcLocationSeparated(server,dimension,x,z,size)
            ||!foundingInfluenceClear(level,owner,x,z,size))return false;
        ClaimData d=data(level);
        for(Claim c:d.claims)if(c.owner.equals(owner)&&c.dimension.equals(dimension)&&c.name.equalsIgnoreCase(holding))return false;
        Claim claim=new Claim(owner,dimension,x,0,z,holding);
        claim.sizeChunks=size;claim.garrison=true;claim.garrisonConfigured=true;
        d.claims.add(claim);d.setDirty();
        DiplomacyManager.recordBorderClaim(server,owner,dimension,x,z);
        return true;
    }
    static boolean hasRegisteredPlayerHolding(MinecraftServer server,UUID owner,String dimension,int x,int z){
        for(Claim c:data(server.overworld()).claims)if(!c.adminPoi&&c.owner.equals(owner)
            &&c.dimension.equals(dimension)&&c.x==x&&c.z==z)return true;
        return false;
    }
    /** Legacy banner holdings are actual player claims, not NPC territories.
     * Expose their existing five possible garrison slots for one-time migration
     * into the managed roster, without building a second tower or adding guards. */
    record LegacyHolding(UUID owner,String name,String dimension,int x,int z,
                         boolean hasGarrison,boolean configured,List<ItemStack> templates){}
    static List<LegacyHolding> legacyGarrisonsForPlayer(ServerPlayer player){
        List<LegacyHolding> result=new ArrayList<>();
        for(Claim c:data(player.server.overworld()).claims)
            if(!c.adminPoi&&DiplomacyManager.ownsHolding(player.server,player.getUUID(),c.owner)){
                List<ItemStack> templates=new ArrayList<>();
                for(ItemStack item:c.garrisonScrolls)templates.add(item.copy());
                result.add(new LegacyHolding(c.owner,c.name,c.dimension,c.x,c.z,
                    c.garrison,c.garrisonConfigured,templates));
            }
        return result;
    }
    /** Move a deferred Y=0 core to the physical NBT tower banner without changing
     * ownership, size, name, siege data or map identity. */
    static void moveRegisteredPlayerBanner(ServerLevel level,UUID owner,String dimension,int x,int z,BlockPos core){
        ClaimData d=data(level);
        for(Claim c:d.claims)if(c.owner.equals(owner)&&c.dimension.equals(dimension)&&c.x==x&&c.z==z){
            c.y=core.getY();d.setDirty();return;
        }
    }

    /** Reconcile older saves where the Y=0 placeholder was deleted by claim cleanup.
     * The territory is already persisted, so this never creates an extra NPC holding. */
    static boolean ensureRegisteredNpcHolding(ServerLevel level,String dimension,int x,int z,
                                              String kingdom,String holding,int size){
        ClaimData d=data(level);
        UUID owner=npcOwnerId(kingdom);
        for(Claim c:d.claims){
            if(!c.dimension.equals(dimension)||c.x!=x||c.z!=z)continue;
            if(!c.owner.equals(owner))return false; // Never steal another owner's claim.
            if(!c.name.equals(holding)){c.name=holding;d.setDirty();}
            return true;
        }
        // Restoring a saved holding is not a new founding: retain the original clearance.
        if(!npcLocationSeparatedWithClearance(level.getServer(),dimension,x,z,size,16))return false;
        Claim c=new Claim(owner,dimension,x,0,z,holding);
        c.sizeChunks=size;d.claims.add(c);d.setDirty();
        BannerClaim.LOGGER.info("Restored missing virtual NPC holding {} / {} at {},{}",kingdom,holding,x,z);
        return true;
    }

    /** Resize an existing NPC claim in-place, preserving its name, owner, banner and history.
     * Check every other saved claim before mutating the footprint; no chunks are loaded. */
    static boolean resizeNpcHolding(MinecraftServer server,String dimension,int x,int z,
                                    String kingdom,String holding,int nextSize){
        if(nextSize<4||nextSize>12)return false;
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return false;
        ClaimData d=data(level);
        Claim target=null;
        for(Claim c:d.claims)if(c.dimension.equals(dimension)&&c.x==x&&c.z==z
            &&c.owner.equals(npcOwnerId(kingdom))&&c.name.equals(holding)){target=c;break;}
        if(target==null||!canResizeHolding(level,target,nextSize))return false;
        target.sizeChunks=nextSize;
        d.setDirty();
        return true;
    }

    /** Recovery-only contraction of the *same* NPC-owned saved claim. The banner,
     * ownership, buildings, and historical identity remain unchanged; blocks are
     * never deleted or loaded. Caller must first enforce military/garrison safety.
     * Player-owned and admin claims cannot be affected by this operation. */
    static boolean shrinkNpcHolding(MinecraftServer server,String dimension,int x,int z,
                                    String kingdom,String holding,int expectedSize,int nextSize){
        if(nextSize<3||nextSize>=expectedSize||expectedSize>12)return false;
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return false;
        ClaimData data=data(level);
        for(Claim claim:data.claims)if(!claim.adminPoi
                &&claim.dimension.equals(dimension)&&claim.x==x&&claim.z==z
                &&claim.owner.equals(npcOwnerId(kingdom))&&claim.name.equals(holding)
                &&claim.sizeChunks==expectedSize){
            claim.sizeChunks=nextSize;
            data.setDirty();
            return true;
        }
        return false;
    }

    private static boolean canResizeHolding(ServerLevel level,Claim target,int nextSize){
        if(nextSize<=target.sizeChunks||nextSize>12)return false;
        int minX=(target.x>>4)-nextSize/2,maxX=minX+nextSize-1;
        int minZ=(target.z>>4)-nextSize/2,maxZ=minZ+nextSize-1;
        // Ensure the old footprint is wholly contained in the new footprint.
        if(minX>minChunkX(target)||maxX<maxChunkX(target)||minZ>minChunkZ(target)||maxZ<maxChunkZ(target))return false;
        // Grandfather existing holdings: upgrading a claim uses the original 16-chunk
        // clearance rule so the new founding distance cannot strand legacy upgrades.
        for(Claim other:data(level).claims){
            if(other==target||!target.dimension.equals(other.dimension))continue;
            if(minX<=maxChunkX(other)+16&&maxX>=minChunkX(other)-16
                &&minZ<=maxChunkZ(other)+16&&maxZ>=minChunkZ(other)-16)return false;
        }
        int left=minX*16,right=maxX*16+15,north=minZ*16,south=maxZ*16+15;
        int oldLeft=minChunkX(target)*16,oldRight=maxChunkX(target)*16+15;
        int oldNorth=minChunkZ(target)*16,oldSouth=maxChunkZ(target)*16+15;
        UUID owner=target.owner;
        if((left<oldLeft&&foreignInfluence(level,owner,left,oldLeft-1,north,south,false))
            ||(right>oldRight&&foreignInfluence(level,owner,oldRight+1,right,north,south,false))
            ||(north<oldNorth&&foreignInfluence(level,owner,oldLeft,oldRight,north,oldNorth-1,false))
            ||(south>oldSouth&&foreignInfluence(level,owner,oldLeft,oldRight,oldSouth+1,south,false)))return false;
        return true;
    }

    /** Place an NPC Holding's white core banner on the battlements of an already-generated tower.
     * Its Y is deliberately not derived from the surface heightmap (which now sees the roof).
     * The saved claim is registered before this method, even if chunks were never loaded. */
    static boolean placeRegisteredNpcBannerAt(ServerLevel level,String dimension,int x,int z,
                                              String kingdom,String holding,BlockPos core) {
        if(!level.hasChunkAt(core))return false;
        ClaimData d=data(level);
        Claim target=null;
        for(Claim c:d.claims)if(c.dimension.equals(dimension)&&c.x==x&&c.z==z
            &&c.owner.equals(npcOwnerId(kingdom))&&c.name.equals(holding)){target=c;break;}
        if(target==null){
            BannerClaim.LOGGER.warn("Missing registered NPC claim for {} / {} at {},{} in {}",kingdom,holding,x,z,dimension);
            return false;
        }
        var state=level.getBlockState(core);
        if(!state.is(Blocks.WHITE_BANNER)){
            if(!state.canBeReplaced()||!level.getBlockState(core.below()).isSolid())return false;
            if(!level.setBlockAndUpdate(core,Blocks.WHITE_BANNER.defaultBlockState()))return false;
        }
        // Migrate legacy ground-level NPC cores without leaving a second white banner behind.
        if(target.y!=0 && target.y!=core.getY()){
            BlockPos previous=new BlockPos(x,target.y,z);
            if(level.hasChunkAt(previous)&&level.getBlockState(previous).is(Blocks.WHITE_BANNER))
                level.setBlockAndUpdate(previous,Blocks.AIR.defaultBlockState());
        }
        // Older tower builds placed their core inside the keep, not on its roof.
        BlockPos oldInterior=core.below(14);
        if(!oldInterior.equals(core) && level.getBlockState(oldInterior).is(Blocks.WHITE_BANNER))
            level.setBlockAndUpdate(oldInterior,Blocks.AIR.defaultBlockState());
        if(target.y!=core.getY()){target.y=core.getY();d.setDirty();}
        return true;
    }

    /** Only place a banner for an already registered claim; do not duplicate its saved record. */
    static boolean placeRegisteredNpcBanner(ServerLevel level,String dimension,int x,int z,
                                             String kingdom,String holding) {
        if(!level.hasChunk(x>>4,z>>4))return false;
        ClaimData d=data(level);
        Claim target=null;
        for(Claim c:d.claims)if(c.dimension.equals(dimension)&&c.x==x&&c.z==z
                &&c.owner.equals(npcOwnerId(kingdom))&&c.name.equals(holding)){target=c;break;}
        if(target==null)return false;
        int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        BlockPos pos=new BlockPos(x,y,z);
        if(level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.WHITE_BANNER)){
            if(target.y!=y){target.y=y;d.setDirty();}return true;
        }
        if(!level.getBlockState(pos).canBeReplaced()||!level.getBlockState(pos.below()).isSolid())return false;
        if(!level.setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.WHITE_BANNER.defaultBlockState()))return false;
        target.y=y;d.setDirty();return true;
    }

    /** Transfer a real NPC holding in saved claim data, without loading its chunk.
     * Never transfers a player-owned or admin claim. */
    static boolean transferNpcHolding(net.minecraft.server.MinecraftServer server,
                                     String dimension,int x,int y,int z,String from,String to,String newName) {
        net.minecraft.resources.ResourceLocation id=net.minecraft.resources.ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        ServerLevel level=server.getLevel(net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.DIMENSION,id));
        if(level==null)return false;
        ClaimData d=data(level);
        Claim c=findClaimByCore(d,dimension,x,y,z);
        if(c==null||!c.owner.equals(npcOwnerId(from))||c.adminPoi)return false;
        c.owner=npcOwnerId(to);c.name=newName;c.liege=null;
        d.setDirty();
        return true;
    }

    /** A won NPC siege remains a real claim until its winning player chooses
     * exactly one outcome. Save the right to choose across logouts/restarts. */
    private record PendingNpcConquest(UUID winner,String dimension,int x,int y,int z,
                                      UUID defenderOwner,long wonAtMillis) {}
    private static boolean stagePlayerNpcConquest(ClaimData saved,MinecraftServer server,
            UUID winner,Claim target){
        if(saved.pendingNpcConquests.containsKey(winner))return false;
        if(!NpcKingdomManager.playerConquestEligible(server,winner,target.dimension,
                target.x,target.y,target.z))return false;
        for(PendingNpcConquest existing:saved.pendingNpcConquests.values())
            if(existing.dimension().equals(target.dimension)&&existing.x()==target.x
                &&existing.z()==target.z)return false;
        saved.pendingNpcConquests.put(winner,new PendingNpcConquest(winner,target.dimension,
            target.x,target.y,target.z,target.owner,System.currentTimeMillis()));
        saved.setDirty();
        return true;
    }

    /** Only this player gets the pending option; web clients cannot invent one. */
    static java.util.Map<String,Object> pendingConquestForWeb(ServerPlayer viewer){
        PendingNpcConquest pending=data(viewer.serverLevel()).pendingNpcConquests.get(viewer.getUUID());
        if(pending==null)return java.util.Map.of();
        java.util.Map<String,Object> result=new java.util.LinkedHashMap<>();
        result.put("dimension",pending.dimension());
        result.put("x",pending.x());result.put("y",pending.y());result.put("z",pending.z());
        result.put("wonAtMillis",pending.wonAtMillis());
        result.put("eligible",NpcKingdomManager.playerConquestEligible(viewer.server,
            viewer.getUUID(),pending.dimension(),pending.x(),pending.y(),pending.z()));
        result.putAll(NpcKingdomManager.playerConquestPreview(viewer,
            pending.dimension(),pending.x(),pending.y(),pending.z()));
        return result;
    }

    /** Permission is the original saved siege victor, not a client-selected
     * identity, coordinate, claim owner, or amount of loot. */
    static String resolvePendingPlayerConquest(ServerPlayer player,String mode){
        ClaimData saved=data(player.serverLevel());
        PendingNpcConquest pending=saved.pendingNpcConquests.get(player.getUUID());
        if(pending==null)return "You have no completed NPC siege awaiting a conquest choice.";
        if(!NpcKingdomManager.playerConquestEligible(player.server,player.getUUID(),
                pending.dimension(),pending.x(),pending.y(),pending.z()))
            return "The won NPC claim is no longer eligible; no reward has been created.";
        ResourceLocation id=ResourceLocation.tryParse(pending.dimension());
        if(id==null)return "The conquered claim's dimension is invalid.";
        ServerLevel level=player.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return "The conquered holding's dimension is unavailable.";
        Claim current=findClaimByCore(saved,pending.dimension(),pending.x(),
            pending.y(),pending.z());
        if(current==null||!pending.defenderOwner().equals(current.owner))
            return "The saved holding has changed owner; this old victory cannot be redeemed.";
        var result=NpcKingdomManager.resolvePlayerConquest(player,
            pending.dimension(),pending.x(),pending.y(),pending.z(),mode.toUpperCase(java.util.Locale.ROOT));
        if(result.applied()){
            saved.pendingNpcConquests.remove(player.getUUID());
            saved.setDirty();
        }
        return result.message();
    }

    /** Exact NPC-to-player claim transfer after a *won* player siege.
     * The defending NPC kingdom must then remove its saved Territory in the
     * same server-thread transaction. No virtual troop roster is converted. */
    static boolean transferNpcHoldingToPlayer(MinecraftServer server,String dimension,
            int x,int y,int z,String defendingKingdom,UUID player,String infrastructure) {
        if(!DiplomacyManager.hasKingdom(server,player))return false;
        String playerKingdom=DiplomacyManager.kingdomForOwner(server,player);
        if(countKingdomHoldings(server,playerKingdom)>=32)return false;
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return false;
        ClaimData d=data(level);
        Claim claim=findClaimByCore(d,dimension,x,y,z);
        if(claim==null||claim.adminPoi||!claim.owner.equals(npcOwnerId(defendingKingdom)))
            return false;
        // Preserve the physical footprint and economic investments when
        // changing the authoritative saved player-claim owner.
        claim.infrastructure.deserialize(infrastructure,claim.sizeChunks);
        claim.owner=player;claim.liege=null;
        claim.garrison=false;claim.garrisonConfigured=false;
        claim.garrisonScrolls.replaceAll(stack->ItemStack.EMPTY);
        claim.extraUpgrades.clear();
        claim.lastIncomeMillis=System.currentTimeMillis();
        d.setDirty();
        DiplomacyManager.recordBorderClaim(server,player,dimension,x,z);
        return true;
    }

    private static Claim playerKingdomTreasuryRecipient(MinecraftServer server,UUID player,long amount){
        String realm=DiplomacyManager.kingdomForOwner(server,player);
        if(realm.isBlank()||!DiplomacyManager.hasKingdom(server,player)||amount<0)return null;
        for(ServerLevel level:server.getAllLevels())
            for(Claim claim:data(level).claims)
                if(!claim.adminPoi&&claim.liege==null
                    &&realm.equals(DiplomacyManager.kingdomForOwner(server,claim.owner))
                    &&claim.balance<=Long.MAX_VALUE-amount)return claim;
        return null;
    }
    static boolean canCreditPlayerKingdomHolding(MinecraftServer server,UUID player,long amount){
        return playerKingdomTreasuryRecipient(server,player,amount)!=null;
    }
    /** Credit a real saved holding balance; no direct inventory / free treasury. */
    static boolean creditPlayerKingdomHolding(MinecraftServer server,UUID player,long amount){
        if(amount<=0)return false;
        Claim receiver=playerKingdomTreasuryRecipient(server,player,amount);
        if(receiver==null)return false;
        receiver.balance+=amount;
        data(server.overworld()).setDirty();
        return true;
    }

    /** Remove a kingdom's registered claim without forcing its chunks to load.
     * Physical blocks are handled by NpcHoldTower and its persistent cleanup queue. */
    static void unregisterNpcHolding(MinecraftServer server,String dimension,int x,int z,String kingdom){
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return;
        ClaimData d=data(level);
        boolean changed=d.claims.removeIf(c->c.dimension.equals(dimension)&&c.x==x&&c.z==z
            &&c.owner.equals(npcOwnerId(kingdom))&&!c.adminPoi);
        if(changed)d.setDirty();
    }

    /** Strictly scoped, no-refund removal of a bankrupt NPC's remote claim.
     * A historical physical tower is deliberately left untouched: no chunks
     * load and no player blocks are erased. Actual claim deletion is atomic.
     */
    static boolean relinquishNpcHoldingForRecovery(MinecraftServer server,String dimension,int x,int z,
            String kingdom,String holding,int expectedSize){
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return false;
        ClaimData d=data(level);Claim target=null;
        for(Claim claim:d.claims)if(!claim.adminPoi&&claim.dimension.equals(dimension)
                &&claim.x==x&&claim.z==z&&claim.owner.equals(npcOwnerId(kingdom))
                &&claim.name.equals(holding)&&claim.sizeChunks==expectedSize){
            target=claim;break;
        }
        if(target==null)return false;
        // Protect all other present claims, including player and admin claims,
        // inside the footprint that would become unclaimed.
        int minX=minChunkX(target),maxX=maxChunkX(target);
        int minZ=minChunkZ(target),maxZ=maxChunkZ(target);
        for(Claim other:d.claims)if(other!=target&&other.dimension.equals(dimension)
                &&minX<=maxChunkX(other)&&maxX>=minChunkX(other)
                &&minZ<=maxChunkZ(other)&&maxZ>=minChunkZ(other))return false;
        if(!d.claims.remove(target))return false;
        d.setDirty();return true;
    }

    /** Remove only the exact NPC-owned Holding at its saved banner core. Never remove a player's claim. */
    static String removeNpcHolding(ServerLevel level, BlockPos pos, String kingdomName) {
        if (!level.hasChunkAt(pos)) return "Holding chunk is not loaded; visit the Holding and retry";
        ClaimData d = data(level);
        String dim = level.dimension().location().toString();
        Claim c = findClaimByCore(d, dim, pos.getX(), pos.getY(), pos.getZ());
        if (c == null) return "No real Holding exists at the recorded core position";
        if (!c.owner.equals(npcOwnerId(kingdomName))) return "Holding is not owned by NPC kingdom " + kingdomName;
        for (Iterator<Breach> it = d.breaches.iterator(); it.hasNext();) {
            Breach breach = it.next();
            if (breach.dimension.equals(dim) && breach.claimX == c.x && breach.claimY == c.y && breach.claimZ == c.z) {
                removeSiegeDisplay(level, breach);
                it.remove();
            }
        }
        d.claims.remove(c);
        if (level.getBlockState(pos).is(Blocks.WHITE_BANNER) || level.getBlockState(pos).is(Blocks.WHITE_WALL_BANNER)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        d.setDirty();
        return null;
    }

    static boolean npcHoldingExists(ServerLevel level, BlockPos pos, String kingdomName) {
        Claim c = findClaimByCore(data(level), level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ());
        return c != null && c.owner.equals(npcOwnerId(kingdomName));
    }

    static boolean npcExpansionClear(ServerLevel level, BlockPos pos, int size) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).canBeReplaced()
            && level.getBlockState(pos.below()).isSolid() && !overlapsAnotherClaim(data(level), level, pos, size);
    }

    private static boolean overlapsAnotherClaim(ClaimData data, ServerLevel level, BlockPos pos) {
        return overlapsAnotherClaim(data, level, pos, 3);
    }

    private static boolean overlapsAnotherClaim(ClaimData data, ServerLevel level, BlockPos pos, int sizeChunks) {
        String dim = level.dimension().location().toString();
        int minX = (pos.getX() >> 4) - sizeChunks / 2;
        int maxX = minX + sizeChunks - 1;
        int minZ = (pos.getZ() >> 4) - sizeChunks / 2;
        int maxZ = minZ + sizeChunks - 1;
        for (Claim c : data.claims) {
            if (!c.dimension.equals(dim)) continue;
            if (minX <= maxChunkX(c) + NEW_HOLDING_CLEARANCE_CHUNKS
                && maxX >= minChunkX(c) - NEW_HOLDING_CLEARANCE_CHUNKS
                && minZ <= maxChunkZ(c) + NEW_HOLDING_CLEARANCE_CHUNKS
                && maxZ >= minChunkZ(c) - NEW_HOLDING_CLEARANCE_CHUNKS) return true;
        }
        return !NpcKingdomManager.playerLocationSeparated(level.getServer(),dim,pos.getX(),pos.getZ(),sizeChunks);
    }

    static boolean foundingInfluenceClear(ServerLevel level,UUID owner,int x,int z,int size){
        int minX=((x>>4)-size/2)*16,minZ=((z>>4)-size/2)*16;
        return !foreignInfluence(level,owner,minX,minX+size*16-1,minZ,minZ+size*16-1,false);
    }

    private static boolean foreignInfluence(ServerLevel level,UUID owner,int minX,int maxX,int minZ,int maxZ,boolean allowAllies){
        MinecraftServer server=level.getServer();
        String dim=level.dimension().location().toString();
        for(Claim c:data(level).claims){
            if(c.adminPoi||!dim.equals(c.dimension)||!HoldingInfrastructure.intersectsInfluence(
                c.x,c.z,HoldingInfrastructure.influenceRadius(c.infrastructure),minX,maxX,minZ,maxZ))continue;
            if(!influenceAccess(server,owner,c.owner,allowAllies))return true;
        }
        return NpcKingdomManager.foreignInfluence(server,dim,owner,minX,maxX,minZ,maxZ,allowAllies);
    }

    static boolean influenceAccess(MinecraftServer server,UUID actor,UUID owner,boolean allowAllies){
        return DiplomacyManager.ownsHolding(server,actor,owner)
            ||(allowAllies&&DiplomacyManager.alliedOwners(server,actor,owner));
    }

    private static boolean wildernessBuildDenied(ClaimData data,ServerLevel level,BlockPos pos,Player player){
        return !canBypass(player)&&findClaim(data,level,pos)==null&&foreignInfluence(level,player.getUUID(),
            pos.getX(),pos.getX(),pos.getZ(),pos.getZ(),true);
    }

    /** Full-footprint separation against every saved player and NPC claim. */
    static boolean npcLocationSeparated(net.minecraft.server.MinecraftServer server,String dimension,int x,int z,int size){
        return npcLocationSeparatedWithClearance(server,dimension,x,z,size,NEW_HOLDING_CLEARANCE_CHUNKS);
    }
    /** Only for re-registering an already saved legacy holding; never for founding a new one. */
    static boolean npcLocationSeparatedLegacy(net.minecraft.server.MinecraftServer server,String dimension,int x,int z,int size){
        return npcLocationSeparatedWithClearance(server,dimension,x,z,size,16);
    }
    private static boolean npcLocationSeparatedWithClearance(net.minecraft.server.MinecraftServer server,
                                                             String dimension,int x,int z,int size,int clearance){
        var id=net.minecraft.resources.ResourceLocation.tryParse(dimension);
        if(id==null)return false;
        var level=server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,id));
        if(level==null)return false;
        int minX=(x>>4)-size/2,maxX=minX+size-1,minZ=(z>>4)-size/2,maxZ=minZ+size-1;
        for(Claim c:data(level).claims){
            if(!dimension.equals(c.dimension))continue;
            if(minX<=maxChunkX(c)+clearance
                &&maxX>=minChunkX(c)-clearance
                &&minZ<=maxChunkZ(c)+clearance
                &&maxZ>=minChunkZ(c)-clearance)return false;
        }
        return true;
    }
    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Player player = event.getPlayer();
        BlockPos pos = event.getPos();
        ClaimData data = data(level);
        BlockState state = event.getState();

        if (isRedBanner(state)) {
            Breach siege = findBreachAt(data, level, pos);
            if (siege != null && !siege.resolved) {
                Claim siegeClaim = findClaimByCore(data, siege.dimension, siege.claimX, siege.claimY, siege.claimZ);
                boolean defender = siegeClaim != null && (siegeClaim.owner.equals(player.getUUID())
                    || (siegeClaim.liege != null && siegeClaim.liege.equals(player.getUUID()))
                    || (siege.npcSiege && DiplomacyManager.alliedOwners(level.getServer(),siegeClaim.owner,player.getUUID())));
                // In test mode the owner may act as the mock attacker. Once test mode is
                // disabled, let that same player switch roles and defend their own claim.
                boolean attacker = isTestMode(player) || (!defender && (siege.attacker.equals(player.getUUID())
                    || (siege.npcSiege && DiplomacyManager.alliedOwners(level.getServer(),siege.attacker,player.getUUID()))));
                if (defender && !attacker && siege.progress > 0) {
                    event.setCanceled(true);
                    player.displayClientMessage(Component.literal("The siege flag is still controlled by the attackers (" + siege.progress + "%). Reduce attacker control to 0% before destroying it."), true);
                    return;
                }
                if (!attacker && !defender && !canBypass(player)) {
                    event.setCanceled(true);
                    return;
                }
                // A defender can remove an unsecured flag only at zero control; the attacker can abandon it.
                if (defender && !attacker && siege.progress > 0) { event.setCanceled(true); return; }
                // Breaking the current active flag repels that breach, but the defenders
                // must also reclaim every previously secured breach before winning the campaign.
                despawnGarrison(level, siege);
                data.breaches.remove(siege);
                removeSiegeDisplay(level, siege);
                if(siege.npcSiege)npcFlagReclaimed(level.getServer(),siege,siegeClaim);
                if (!siege.npcSiege && defender && !attacker && siegeClaim != null) {
                    if (!hasCampaignBreaches(data, siegeClaim)) {
                        finishRepelledSiege(data, level, siegeClaim, siege);
                    } else {
                        player.displayClientMessage(Component.literal("This breach has been repelled. Reclaim every orange breached chunk to win the defense."), false);
                        playerMessage(level.getServer(), siege.attacker, "The defenders repelled your active breach, but the siege continues while previously breached chunks remain.");
                    }
                }
                data.setDirty();
                return;
            }
            // Defenders can reclaim a secured breach by breaking its banner. Attackers
            // cannot remove secured banners to prevent defenders from clearing the path.
            if (siege != null && siege.resolved) {
                Claim siegeClaim = findClaimByCore(data, siege.dimension, siege.claimX, siege.claimY, siege.claimZ);
                boolean defender = siegeClaim != null && (siegeClaim.owner.equals(player.getUUID())
                    || (siegeClaim.liege != null && siegeClaim.liege.equals(player.getUUID()))
                    || (siege.npcSiege && DiplomacyManager.alliedOwners(level.getServer(),siegeClaim.owner,player.getUUID())));
                // The original tester becomes a defender when test mode is turned off.
                boolean attacker = isTestMode(player) || (!defender && (siege.attacker.equals(player.getUUID())
                    || (siege.npcSiege && DiplomacyManager.alliedOwners(level.getServer(),siege.attacker,player.getUUID()))));
                if (defender && !attacker && siege.mapPathVisible) {
                    if (!isInnermostBreach(data, siegeClaim, siege)) {
                        event.setCanceled(true);
                        player.displayClientMessage(Component.literal("Reclaim the innermost breached chunk first; work outward toward the claim border."), true);
                        return;
                    }
                    if (siege.progress > 0) {
                        event.setCanceled(true);
                        player.displayClientMessage(Component.literal("This breached flag is still at " + siege.progress + "%. Defenders must reduce it to 0% before breaking it."), true);
                        return;
                    }
                    data.breaches.remove(siege);
                    removeSiegeDisplay(level, siege);
                    if(siege.npcSiege)npcFlagReclaimed(level.getServer(),siege,siegeClaim);
                    if (!siege.npcSiege && siegeClaim != null && !hasCampaignBreaches(data, siegeClaim)) {
                        finishRepelledSiege(data, level, siegeClaim, siege);
                    } else {
                        player.displayClientMessage(Component.literal("Breached chunk reclaimed. Move to the next innermost red flag and push it to 0%."), false);
                    }
                    data.setDirty();
                    return;
                }
                event.setCanceled(true);
                data.setDirty();
                return;
            }
        }

        if (protectedFrom(data, level, pos, player)||wildernessBuildDenied(data,level,pos,player)) {
            event.setCanceled(true);
            return;
        }

        if (isWhiteBanner(state)) {
            Claim core = findClaimByCore(data, level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ());
            if (core != null) {
                event.setCanceled(true);
                player.displayClientMessage(Component.literal(core.owner.equals(player.getUUID())
                        ? "Claim banners cannot be broken. Right-click your banner and type remove to confirm claim removal."
                        : "Only the claim owner can remove this claim, by right-clicking its banner and typing remove."), true);
            }
        }
    }

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)) return;

        // The Claim Ledger should work on air as well as on blocks.
        if (event.getItemStack().is(LedgerItems.LEDGER.get())) {
            useClaimLedger(level, player);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (event.getItemStack().is(Blocks.WHITE_BANNER.asItem()) || event.getItemStack().is(Blocks.WHITE_WALL_BANNER.asItem())) {
            int currentSize = selectedClaimSize(player);
            int nextSize = currentSize == 3 ? 6 : currentSize == 6 ? 9 : currentSize == 9 ? 12 : 3;
            SELECTED_CLAIM_SIZES.put(player.getUUID(), nextSize);
            player.displayClientMessage(Component.literal("Next claim size: " + nextSize + "x" + nextSize + " chunks — costs " + DiplomacyManager.playerCost(player,"founding",claimCost(nextSize)) + " emeralds when founded."), true);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (!event.getItemStack().is(Items.RED_BANNER)) return;

        String currentMode = HELD_FLAG_MODES.getOrDefault(player.getUUID(), "RAID");
        ClaimData claimData = data(level);
        if (player.isShiftKeyDown()) {
            // Sneak-right-click while holding a banner selects/cycles the liberation target.
            if (!currentMode.equals("REBEL")) {
                HELD_FLAG_MODES.put(player.getUUID(), "REBEL");
                Claim target = firstVassalClaim(claimData, player.getUUID());
                if (target == null) HELD_FLAG_TARGETS.remove(player.getUUID());
                else HELD_FLAG_TARGETS.put(player.getUUID(), target);
                player.displayClientMessage(Component.literal(target == null
                        ? "Held red banner set to REBELLION, but you have no vassalized claim available to liberate."
                        : "Held red banner set to REBELLION. Liberation target: " + target.name + "."), true);
            } else {
                Claim currentTarget = HELD_FLAG_TARGETS.get(player.getUUID());
                Claim nextTarget = nextVassalClaim(claimData, player.getUUID(), currentTarget);
                if (nextTarget == null) {
                    HELD_FLAG_TARGETS.remove(player.getUUID());
                    player.displayClientMessage(Component.literal("No vassalized claim is available to liberate."), true);
                } else {
                    HELD_FLAG_TARGETS.put(player.getUUID(), nextTarget);
                    player.displayClientMessage(Component.literal("Liberation target: " + nextTarget.name + "."), true);
                }
            }
        } else {
            String nextMode = currentMode.equals("RAID") ? "REBEL" : "RAID";
            HELD_FLAG_MODES.put(player.getUUID(), nextMode);
            if (nextMode.equals("REBEL")) {
                Claim target = HELD_FLAG_TARGETS.getOrDefault(player.getUUID(), firstVassalClaim(claimData, player.getUUID()));
                if (target != null) HELD_FLAG_TARGETS.put(player.getUUID(), target);
                player.displayClientMessage(Component.literal(target == null
                        ? "Held red banner set to REBELLION. You have no vassalized claim available to liberate."
                        : "Held red banner set to REBELLION. Liberation target: " + target.name + "."), true);
            } else {
                player.displayClientMessage(Component.literal("Held red banner set to RAID."), true);
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)) return;
        ClaimData claimData = data(level);
        BlockPos clicked = event.getPos();
        BlockState clickedState = level.getBlockState(clicked);
        // Planted siege flags cannot be mode-switched with sneak-right-click: this prevents accidental progress resets.
        // Configure RAID/REBELLION with a held red banner before placing it. Normal right-click on a planted
        // rebellion flag can still cycle its liberation target without changing capture progress.
        if (isRedBanner(clickedState)) {
            Breach breach = findBreachAt(claimData, level, clicked);
            if (breach != null && (breach.attacker.equals(player.getUUID()) || isTestMode(player))) {
                if (player.isShiftKeyDown()) {
                    player.displayClientMessage(Component.literal("Sneak-right-clicking a planted siege flag has no effect. Set the mode with a held red banner before placing it."), true);
                } else if (breach.mode.equals("REBEL")) {
                    breach.targetClaim = nextVassalClaim(claimData, player.getUUID(), breach.targetClaim);
                    player.displayClientMessage(Component.literal(breach.targetClaim == null ? "No vassalized claim available to liberate." : "Rebellion target: " + breach.targetClaim.name), true);
                } else {
                    player.displayClientMessage(Component.literal("Siege mode: RAID. Set the next flag mode with a held red banner before placing it."), true);
                }
                claimData.setDirty();
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
        }
        // A writable book on the existing core starts a rename prompt.
        if (isWhiteBanner(clickedState) && event.getItemStack().is(Items.WRITABLE_BOOK)) {
            Claim core = findClaimByCore(claimData, level.dimension().location().toString(), clicked.getX(), clicked.getY(), clicked.getZ());
            if (core != null && (core.owner.equals(player.getUUID()) || canBypass(player))) {
                PENDING_RENAMES.put(player.getUUID(), core);
                player.displayClientMessage(Component.literal("Enter the new name for " + core.name + " in chat (1–32 characters), or type cancel."), false);
                event.setCanceled(true); event.setCancellationResult(InteractionResult.SUCCESS); return;
            }
        }
        if (isWhiteBanner(clickedState)) {
            // Minecraft invokes block interaction once per hand. Handle core removal
            // only for the main hand so the confirmation is never sent twice.
            if (event.getHand() == InteractionHand.OFF_HAND) return;
            Claim core = findClaimByCore(claimData, level.dimension().location().toString(), clicked.getX(), clicked.getY(), clicked.getZ());
            if (core != null) {
                if (core.owner.equals(player.getUUID()) || (isTestMode(player) && player.hasPermissions(2))) {
                    PENDING_REMOVALS.put(player.getUUID(), core);
                    PENDING_CLAIMS.remove(player.getUUID());
                    PENDING_RENAMES.remove(player.getUUID());
                    player.displayClientMessage(Component.literal("WARNING: This will permanently remove claim '" + core.name + "'. Type remove in chat to confirm, or cancel to keep it."), false);
                } else {
                    player.displayClientMessage(Component.literal("Only the claim owner can remove this claim."), true);
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
        }
        // Ordinary white-banner items are decorative. Placement is no longer a
        // source of new claims; the existing core interactions above still work.
        // The ordinary book is the Claim Ledger. It is handled here for block clicks,
        // and in onRightClickItem for right-clicking air.
        if (event.getItemStack().is(LedgerItems.LEDGER.get())) {
            useClaimLedger(level, player);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        // Allow an enemy to place a red siege banner on a claimed chunk's surface.
        if (event.getItemStack().is(Blocks.RED_BANNER.asItem()) || event.getItemStack().is(Blocks.RED_WALL_BANNER.asItem())) {
            BlockPos target = clicked.relative(event.getFace());
            Claim targetClaim = findClaim(claimData, level, target);
            if (targetClaim != null && (!targetClaim.owner.equals(player.getUUID()) || isTestMode(player)) && (!canBypass(player) || isTestMode(player) || targetClaim.adminPoi)) {
                if (!canBeginSiege(level,player) ||
                    !PatrolManager.hasOrganizedSiegeRegiment(level.getServer(),player.getUUID(),
                        level.dimension().location().toString(),target.getX(),target.getZ())) {
                    event.setCanceled(true);event.setCancellationResult(InteractionResult.FAIL);
                    player.displayClientMessage(Component.literal("Disorganized regiments cannot support a holding assault."),true);
                }
                return;
            }
        }
        if (protectedFrom(claimData, level, clicked, player)) event.setCanceled(true);
    }

    private static Breach findBreachAt(ClaimData data, ServerLevel level, BlockPos pos) {
        for (Breach b : data.breaches) if (b.dimension.equals(level.dimension().location().toString()) && b.flagX == pos.getX() && b.flagY == pos.getY() && b.flagZ == pos.getZ()) return b;
        return null;
    }

    private static Claim firstVassalClaim(ClaimData data, UUID owner) {
        for (Claim c : data.claims) if (c.owner.equals(owner) && c.liege != null) return c;
        return null;
    }

    private static Claim nextVassalClaim(ClaimData data, UUID owner, Claim current) {
        List<Claim> eligible = new ArrayList<>();
        for (Claim c : data.claims) if (c.owner.equals(owner) && c.liege != null) eligible.add(c);
        if (eligible.isEmpty()) return null;
        int idx = eligible.indexOf(current);
        return eligible.get((idx + 1) % eligible.size());
    }

    private static final long INTRIGUE_DURATION = 24L * 60 * 60 * 1000;
    private static String intrigueKey(Claim c) { return c.dimension + ":" + c.x + ":" + c.y + ":" + c.z; }
    private static final class IntrigueEffect {
        UUID actor; long start, until; String operation;
        IntrigueEffect(UUID actor,long start,long until,String operation){this.actor=actor;this.start=start;this.until=until;this.operation=operation;}
    }
    public static void performIntrigue(ServerPlayer player, IntrigueActionPayload action) {
        ClaimData state = data(player.server.overworld());
        Claim target = findClaimByCore(state, action.dimension(), action.x(), action.y(), action.z());
        if (target == null) {player.sendSystemMessage(Component.literal("Territory no longer exists."));return;}
        if (!DiplomacyManager.hasKingdom(player.server,player.getUUID())) {player.sendSystemMessage(Component.literal("Join a kingdom first."));return;}
        UUID owner = target.liege != null ? target.liege : target.owner;
        if (DiplomacyManager.ownsHolding(player.server,player.getUUID(),owner)) {player.sendSystemMessage(Component.literal("Cannot target your own kingdom."));return;}
        if (!"HOSTILE".equals(DiplomacyManager.relation(player.server,player.getUUID(),owner))) {player.sendSystemMessage(Component.literal("Target must be a hostile kingdom."));return;}
        boolean embargo = "embargo".equals(action.operation());
        boolean sabotage = "sabotage".equals(action.operation());
        boolean intelligence = "intelligence".equals(action.operation());
        boolean bribe = "bribe".equals(action.operation());
        boolean unrest = "unrest".equals(action.operation());
        boolean contamination = "contamination".equals(action.operation());
        if (!embargo && !sabotage && !intelligence && !bribe && !unrest && !contamination) return;
        if ((bribe || unrest || contamination) && target.adminPoi) { player.sendSystemMessage(Component.literal("Select an enemy Holding.")); return; }
        if (unrest && target.liege == null) { player.sendSystemMessage(Component.literal("Incite Unrest requires a vassalized Holding.")); return; }
        if (embargo && (!target.adminPoi || target.resourceOutputs.isEmpty() || target.liege == null)) {player.sendSystemMessage(Component.literal("Embargo requires a producing, captured Crown Estate."));return;}
        if (sabotage && target.adminPoi) {player.sendSystemMessage(Component.literal("Sabotage targets enemy Holdings, not Crown Estates."));return;}
        if (embargo && state.claims.stream().noneMatch(c -> c.adminPoi && c.liege != null &&
                DiplomacyManager.ownsHolding(player.server,player.getUUID(),c.liege))) {
            player.sendSystemMessage(Component.literal("Your kingdom needs a captured Crown Estate treasury to receive diverted resources."));return;
        }
        String key = intrigueKey(target);
        Map<String,IntrigueEffect> effects = switch (action.operation()) {
            case "embargo" -> state.embargoes;
            case "sabotage" -> state.sabotages;
            case "intelligence" -> state.intelligence;
            case "bribe" -> state.bribes;
            case "unrest" -> state.unrest;
            default -> state.contamination;
        };
        IntrigueEffect existing = effects.get(key);
        if (existing != null && existing.until > System.currentTimeMillis()) {player.sendSystemMessage(Component.literal("This territory already has an active " + action.operation() + "."));return;}
        int cost = DiplomacyManager.playerCost(player,action.operation(),embargo ? 300 : sabotage ? 400 : intelligence ? 400 : bribe ? 600 : unrest ? 750 : 450);
        if (countEmeralds(player) < cost) {player.sendSystemMessage(Component.literal("Requires " + cost + " emeralds."));return;}
        consumeEmeralds(player,cost);
        // Player intelligence/counterintelligence infrastructure is real defense:
        // hostile operations can fail, but the attacker still pays the agreed cost.
        int resistance=Math.max(0,Math.min(75,target.infrastructure.effect("sabotageResist")));
        if(resistance>0 && player.getRandom().nextInt(100)<resistance){
            player.sendSystemMessage(Component.literal("Counterintelligence at "+target.name+
                " prevented "+action.operation()+". Cost paid: "+cost+" emeralds."));
            ServerPlayer warned=player.server.getPlayerList().getPlayer(owner);
            if(warned!=null)warned.sendSystemMessage(Component.literal(
                "Your holding "+target.name+" thwarted a hostile operation."));
            return;
        }
        long duration = intelligence ? 15L * 60 * 1000 : INTRIGUE_DURATION;
        effects.put(key,new IntrigueEffect(player.getUUID(),System.currentTimeMillis(),System.currentTimeMillis()+duration,action.operation()));
        if (intelligence) {
            long treasury = 0;
            StringBuilder upgrades = new StringBuilder();
            for (Claim c : state.claims) {
                UUID controller = c.liege != null ? c.liege : c.owner;
                if (controller != null && DiplomacyManager.ownsHolding(player.server,owner,controller)) {
                    treasury += c.balance;
                    if (!c.adminPoi) upgrades.append(c.name).append(": ")
                        .append(c.extraUpgrades).append(" | Garrison ").append(c.garrison)
                        .append(" | Fortifications ").append(c.fortifications)
                        .append(" | Administration ").append(c.administration)
                        .append(" | Bulwark ").append(c.bulwark).append("; ");
                }
            }
            player.sendSystemMessage(Component.literal("Intelligence report: " + treasury + " uncollected emeralds. Upgrades: " + upgrades));
        }
        state.setDirty();
        ServerPlayer defender = player.server.getPlayerList().getPlayer(owner);
        if(defender != null) defender.sendSystemMessage(Component.literal("Your territory " + target.name + " is affected by " + (embargo?"a trade embargo":"sabotage") + " for 24 hours."));
        player.sendSystemMessage(Component.literal(action.operation() + " activated on " + target.name + " ("+cost+" emeralds)."));
    }
    public static void openGarrisonMenu(ServerPlayer player, GarrisonMenuPayload request) {
        var data = data(player.serverLevel());
        Claim target = null;
        for (Claim claim : data.claims) {
            if (claim.dimension.equals(request.dimension()) && claim.x == request.x() && claim.y == request.y() && claim.z == request.z()) { target = claim; break; }
        }
        if (target == null || !target.garrison || !target.owner.equals(player.getUUID())) {
            player.sendSystemMessage(Component.literal("You must own this Holding's garrison to configure it."));
            return;
        }
        MilitaryHoldingSecurity.requireSecure(player.server,target.owner,target.dimension,target.x,target.z);
        // A managed garrison has a ten-slot authoritative soldier roster. The
        // obsolete five-slot template menu must not silently overwrite it.
        if(PlayerHoldingConstruction.isManaged(player.server,target.owner,
                target.dimension,target.x,target.z)){
            player.sendSystemMessage(Component.literal(
                "This holding uses individual soldiers. Configure its garrison in Ledger > My Kingdom > Holdings."));
            return;
        }
        final Claim holding = target;
        final boolean[] loadingGarrison = {true};
        net.minecraft.world.SimpleContainer slots = new net.minecraft.world.SimpleContainer(5) {
            @Override public int getMaxStackSize() { return 1; }
            @Override public boolean canPlaceItem(int slot, ItemStack stack) {
                if (slot >= 5 || stack.isEmpty()) return false;
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                return HywTroopItems.isUnit(stack);
            }
            @Override public void setChanged() {
                super.setChanged();
                if (loadingGarrison[0]) return;
                for (int i=0;i<5;i++) {
                    ItemStack template = getItem(i).copy();
                    if (!template.isEmpty()) template.setCount(1);
                    holding.garrisonScrolls.set(i, template);
                }
                holding.garrisonConfigured = true;
                data.setDirty();
            }
        };
        boolean wasConfigured = holding.garrisonConfigured;
        for (int i=0;i<5;i++) slots.setItem(i,holding.garrisonScrolls.get(i).copy());
        holding.garrisonConfigured = wasConfigured;
        loadingGarrison[0] = false;
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
            (id,inventory,who) -> new TroopInventoryMenu(id,inventory,slots,5),
            Component.literal("Garrison - " + holding.name)));
    }


    /** Player and NPC kingdoms purchase the same charter levels, for the same
     * base price, growth and slot occupancy. The holder must be a legal ruler;
     * no arbitrary client-provided bonuses or treasury values are accepted. */
    static String changeInfrastructure(ServerPlayer player,String dimension,int x,int y,int z,
                                       String category,String action,String charter){
        if(!DiplomacyManager.isKingdomLeader(player.server,player.getUUID()))
            throw new IllegalArgumentException("Only your kingdom leader may authorize development charters");
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        if(id==null)throw new IllegalArgumentException("Invalid dimension");
        ServerLevel level=player.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)throw new IllegalArgumentException("Dimension is unavailable");
        ClaimData saved=data(level);
        Claim c=findClaimByCore(saved,dimension,x,y,z);
        if(c==null||c.adminPoi||!DiplomacyManager.ownsHolding(player.server,player.getUUID(),c.owner))
            throw new IllegalArgumentException("Not an owned player kingdom holding");
        MilitaryHoldingSecurity.requireSecure(player.server,c.owner,c.dimension,c.x,c.z);
        if("expand".equals(action)){
            int next=Math.max(4,c.sizeChunks+1);
            if(next>HoldingInfrastructure.maxFootprint(c.infrastructure))
                throw new IllegalArgumentException("Upgrade Defensive Works to unlock a larger footprint");
            if(!canResizeHolding(level,c,next))
                throw new IllegalArgumentException("Expansion overlaps nearby claims or enters foreign influence");
            int growth=NpcKingdomManager.holdingUpgradeGrowth(next);
            int price=DiplomacyManager.playerCost(player,"upgrade",NpcStrategicMath.upgradeBasePrice(next));
            if(c.infrastructureGrowth<growth||countEmeralds(player)<price)
                throw new IllegalArgumentException("Expansion requires "+price+" emeralds and "+growth+" growth");
            consumeEmeralds(player,price);
            c.infrastructureGrowth-=growth;
            c.sizeChunks=next;
            saved.setDirty();
            for(ServerPlayer viewer:player.server.getPlayerList().getPlayers())sendMapSnapshot(viewer);
            String result="Expanded "+c.name+" to "+next+" × "+next+" chunks";
            player.sendSystemMessage(Component.literal(result));
            return result;
        }
        HoldingInfrastructure.Category kind=HoldingInfrastructure.parse(category);
        if(kind==null)throw new IllegalArgumentException("Unknown infrastructure category");
        if(!action.equals("build")&&!action.equals("specialize")&&!action.equals("upgrade")&&!action.equals("demolish"))
            throw new IllegalArgumentException("Unknown infrastructure action");
        String rejection=c.infrastructure.rejection(c.sizeChunks,kind,action,charter);
        if(!rejection.isEmpty())throw new IllegalArgumentException(rejection);
        var price=c.infrastructure.price(kind,action);
        if(c.infrastructureGrowth<price.growth())
            throw new IllegalArgumentException("Requires "+price.growth()+" growth points; available "+c.infrastructureGrowth);
        int emeralds=DiplomacyManager.playerCost(player,"infrastructure",price.emeralds());
        if(ClaimEvents.countEmeralds(player)<emeralds)
            throw new IllegalArgumentException("Requires "+emeralds+" emeralds to develop this holding");
        // Demolition has no reimbursement and destroys the entire investment.
        if(emeralds>0)ClaimEvents.consumeEmeralds(player,emeralds);
        c.infrastructure.apply(c.sizeChunks,kind,action,charter);
        c.infrastructureGrowth-=price.growth();saved.setDirty();
        ClaimEvents.sendMapSnapshot(player);
        String outcome=action+" "+kind.label+" at "+c.name+" (-"+emeralds+
            " emeralds, -"+price.growth()+" growth; "+c.infrastructure.slotsUsed()+"/"+
            c.infrastructure.slotsAvailable(c.sizeChunks)+" slots occupied)";
        player.sendSystemMessage(Component.literal(outcome));
        return outcome;
    }
    /** Resolve current Great Work owners from actual saved claim ownership, without chunk loads. */
    static String holdingRealmAt(MinecraftServer server,String dimension,int x,int z){
        for(ServerLevel level:server.getAllLevels())for(Claim c:data(level).claims)
            if(!c.adminPoi&&c.dimension.equals(dimension)&&c.x==x&&c.z==z)
                return DiplomacyManager.kingdomForOwner(server,c.owner);
        // NPC-controlled holdings are virtual and are not normally mirrored as
        // player claims. Great Works must still recognize them after conquest.
        return NpcKingdomManager.realmHoldingAt(server,dimension,x,z);
    }

    /** Shared paid, server-validated player construction; unique world reservation. */
    static String constructGreatWork(ServerPlayer player,String dimension,int x,int y,int z,String type){
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        ServerLevel level=id==null?null:player.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)throw new IllegalArgumentException("Unknown dimension");
        ClaimData saved=data(level);Claim hold=findClaimByCore(saved,dimension,x,y,z);
        if(hold==null||hold.adminPoi||!DiplomacyManager.ownsHolding(player.server,player.getUUID(),hold.owner))
            throw new IllegalArgumentException("You do not own this holding");
        MilitaryHoldingSecurity.requireSecure(player.server,hold.owner,dimension,x,z);
        String rejection=GreatWorks164.rejection(player.server,type,dimension,x,z,hold.sizeChunks,hold.infrastructure);
        if(!rejection.isEmpty())throw new IllegalArgumentException(rejection);
        if(hold.infrastructureGrowth<GreatWorks164.GROWTH)
            throw new IllegalArgumentException("Requires "+GreatWorks164.GROWTH+" local growth points");
        int price=DiplomacyManager.playerCost(player,"great_work",GreatWorks164.COST);
        if(countEmeralds(player)<price)throw new IllegalArgumentException("Requires "+price+" emeralds");
        consumeEmeralds(player,price);
        hold.infrastructureGrowth-=GreatWorks164.GROWTH;
        GreatWorks164.complete(player.server,type,dimension,x,z,hold.sizeChunks,hold.infrastructure,
            player.server.overworld().getGameTime());
        saved.setDirty();sendMapSnapshot(player);
        String result="Completed world-unique Pestilent Crucible at "+hold.name+" (-"+price+" emeralds)";
        player.sendSystemMessage(Component.literal(result));return result;
    }

    static int infrastructureEffectAt(MinecraftServer server,String dimension,int x,int z,String effect){
        ResourceLocation id=ResourceLocation.tryParse(dimension);
        ServerLevel level=id==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(level==null)return 0;
        for(Claim c:data(level).claims)if(!c.adminPoi&&c.dimension.equals(dimension)
            &&c.x==x&&c.z==z)return c.infrastructure.effect(effect);
        return 0;
    }
    static int playerKingdomInfrastructureBest(MinecraftServer server,java.util.UUID owner,String effect){
        int best=0;String kingdom=DiplomacyManager.kingdomForOwner(server,owner);
        for(ServerLevel level:server.getAllLevels())for(Claim c:data(level).claims)
            if(!c.adminPoi&&kingdom.equals(DiplomacyManager.kingdomForOwner(server,c.owner)))
                best=Math.max(best,c.infrastructure.effect(effect));
        return best;
    }

    public static void purchaseGarrison(ServerPlayer player, HoldingUpgradePayload request) {
        ClaimData state = data(player.serverLevel());
        Claim target = findClaimByCore(state, request.dimension(), request.x(), request.y(), request.z());
        if (target == null || !(DiplomacyManager.ownsHolding(player.server, player.getUUID(), target.owner) || (target.adminPoi && player.getUUID().equals(target.liege)))) {
            player.sendSystemMessage(Component.literal("You can only upgrade territory owned by your kingdom.")); return;
        }
        String kind = request.upgrade();
        MilitaryHoldingSecurity.requireSecure(player.server,target.owner,target.dimension,target.x,target.z);
        if (!kind.equals("garrison") && !kind.equals("fortifications") && !kind.equals("administration") && !kind.equals("bulwark") && !kind.equals("provisions") && !kind.equals("counterworks") && !kind.equals("border_watch") && !kind.equals("last_stand")) return;
        if (target.adminPoi && !kind.equals("administration")) {
            player.sendSystemMessage(Component.literal("Crown Estates can only purchase Estate Administration.")); return;
        }
        boolean purchased = switch(kind) {
            case "garrison" -> target.garrison;
            case "fortifications" -> target.fortifications;
            case "administration" -> target.administration;
            case "bulwark" -> target.bulwark;
            default -> target.extraUpgrades.contains(kind);
        };
        if (purchased) { player.sendSystemMessage(Component.literal("This upgrade is already purchased.")); return; }
        if (kind.equals("bulwark") && state.claims.stream().anyMatch(c ->
                c.owner.equals(target.owner) && c.liege == null && state.breaches.stream().anyMatch(b ->
                !b.resolved && b.dimension.equals(c.dimension) && b.claimX == c.x && b.claimY == c.y && b.claimZ == c.z))) {
            player.sendSystemMessage(Component.literal("You cannot establish a Bulwark while your kingdom is under siege.")); return;
        }
        int cost = switch(kind) { case "garrison" -> 500; case "fortifications" -> 750; case "administration" -> 600; case "bulwark" -> 1000; case "provisions" -> 650; case "counterworks" -> 700; case "border_watch" -> 500; case "last_stand" -> 900; default -> 0; };
        cost=DiplomacyManager.playerCost(player,kind,cost);
        if (countEmeralds(player) < cost) { player.sendSystemMessage(Component.literal("Requires " + cost + " emeralds.")); return; }
        consumeEmeralds(player, cost);
        switch(kind) {
            case "garrison" -> target.garrison = true;
            case "fortifications" -> target.fortifications = true;
            case "administration" -> target.administration = true;
            case "bulwark" -> target.bulwark = true;
            default -> target.extraUpgrades.add(kind);
        }
        state.setDirty();
        player.sendSystemMessage(Component.literal(kind + " purchased for " + target.name + "."));
        openLedger(player.serverLevel(), player);
    }


    private static void applySiegeUpgradeEffects(ServerLevel level, Breach breach, Claim claim) {
        if (claim.extraUpgrades.isEmpty()) return;
        int threshold = claim.fortifications ? 150 : 75;
        if (claim.extraUpgrades.contains("last_stand") && !breach.lastStandTriggered && breach.progress >= threshold) {
            breach.lastStandTriggered = true;
            breach.lastStandUntil = level.getGameTime() + 1200L;
        }
        BlockPos flag = new BlockPos(breach.flagX, breach.flagY, breach.flagZ);
        for (ServerPlayer player : level.players()) {
            if (findClaim(data(level), level, player.blockPosition()) != claim) continue;
            boolean defender = DiplomacyManager.ownsHolding(level.getServer(), player.getUUID(), claim.owner)
                || player.getUUID().equals(claim.owner);
            PlayerKingdomIdentity.siegePassives(player,defender);
            if (defender && claim.extraUpgrades.contains("provisions")) {
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 60, 0, true, false));
            } else if (!defender && claim.extraUpgrades.contains("counterworks")) {
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN, 60, 1, true, false));
            }
            if (defender && breach.lastStandUntil > level.getGameTime() && player.blockPosition().distSqr(flag) <= 24 * 24) {
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 60, 0, true, false));
            }
        }
        if (claim.extraUpgrades.contains("provisions") || breach.lastStandUntil > level.getGameTime()) {
            for (Entity entity : level.getEntities(null, new AABB(flag).inflate(48))) {
                if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)) continue;
                if (!entity.getTags().contains(garrisonDefenderTag(claim))) continue;
                if (claim.extraUpgrades.contains("provisions")) living.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 60, 0, true, false));
                if (breach.lastStandUntil > level.getGameTime() && entity.blockPosition().distSqr(flag) <= 24 * 24) living.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 60, 0, true, false));
            }
        }
    }

    private static void spawnGarrison(ServerLevel level, Breach breach, Claim claim) {
        UUID claimOwner = claim.owner;
        java.util.Random random = new java.util.Random();
        java.util.List<ItemStack> pool = new java.util.ArrayList<>();
        for (ItemStack option : claim.garrisonScrolls) if (!option.isEmpty()) pool.add(option);
        java.util.List<PlayerHoldingConstruction.GarrisonSlot> detachment =
            PlayerHoldingConstruction.defenders(level.getServer(),claim.owner,claim.dimension,claim.x,claim.z);
        boolean managed=PlayerHoldingConstruction.isManaged(level.getServer(),claim.owner,claim.dimension,claim.x,claim.z);
        if (pool.isEmpty() && claim.garrisonConfigured && !managed) return;
        int count=managed?detachment.size():5;
        for (int i = 0; i < count; i++) {
            int x = (breach.chunkX << 4) + 2 + random.nextInt(12);
            int z = (breach.chunkZ << 4) + 2 + random.nextInt(12);
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            PlayerHoldingConstruction.GarrisonSlot saved=managed?detachment.get(i):null;
            ItemStack scroll = managed
                ? saved.soldier()!=null&&saved.soldier().scroll!=null&&!saved.soldier().scroll.isEmpty()
                    ?saved.soldier().scroll.copy()
                    :new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(saved.item())))
                : pool.isEmpty() ? ItemStack.EMPTY : pool.get(random.nextInt(pool.size()));
            Entity warrior = null;
            int equipmentTier = 0;
            if (!scroll.isEmpty()) {
                try {
                    Object scrollItem = scroll.getItem();
                    var getEntityType = scrollItem.getClass().getMethod("getEntityType");
                    Object result = getEntityType.invoke(scrollItem);
                    if (result instanceof EntityType<?> entityType) {
                        warrior = entityType.create(level);
                        try { equipmentTier = ((Number)scrollItem.getClass().getMethod("getEquipmentLevel").invoke(scrollItem)).intValue(); }
                        catch (ReflectiveOperationException ignored) { /* Artillery may have no equipment tier. */ }
                    }
                } catch (ReflectiveOperationException ignored) { }
            } else {
                // Unconfigured legacy garrisons retain their original five warriors.
                var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("hundred_years_war", "warrior"));
                if (type.isPresent()) warrior = type.get().create(level);
            }
            if (warrior == null) continue;
            if(saved!=null){
                // A soldier belongs to exactly one saved garrison slot, even if
                // two siege flags are planted or the area is chunk-reloaded.
                String siteId=saved.id();int tier=saved.tier(),slot=saved.slot();
                boolean duplicate=false;
                for(Entity nearby:level.getEntities(null,new AABB(new BlockPos(claim.x,level.getMinBuildHeight(),claim.z)).inflate(160,512,160)))
                    if(siteId.equals(nearby.getPersistentData().getString("BannerClaimPlayerGarrisonSite"))
                        &&nearby.getPersistentData().getInt("BannerClaimPlayerGarrisonTier")==tier
                        &&nearby.getPersistentData().getInt("BannerClaimPlayerGarrisonSlot")==slot){duplicate=true;break;}
                if(duplicate)continue;
                warrior.getPersistentData().putString("BannerClaimPlayerGarrisonSite",siteId);
                warrior.getPersistentData().putInt("BannerClaimPlayerGarrisonTier",tier);
                warrior.getPersistentData().putInt("BannerClaimPlayerGarrisonSlot",slot);
            }
            warrior.moveTo(x + 0.5, y, z + 0.5, random.nextFloat() * 360F, 0F);
            // HYW units and vanilla TamableAnimals expose an ownership UUID.
            // Arbitrary spawn-egg mobs do not necessarily support taming or allegiance.
            if (warrior instanceof net.minecraft.world.entity.TamableAnimal tameable) {
                tameable.setOwnerUUID(claimOwner);
                tameable.setTame(true, true);
            } else {
                try {
                    warrior.getClass().getMethod("setOwnerUUID", UUID.class).invoke(warrior, claimOwner);
                } catch (ReflectiveOperationException ignored) { }
            }
            try {
                warrior.getClass().getMethod("setEquipment", int.class).invoke(warrior, equipmentTier);
            } catch (ReflectiveOperationException ignored) { }
            if(saved!=null&&saved.soldier()!=null){
                FactionBlueprints.apply(warrior,saved.soldier().spec);
                if(saved.soldier().veteranLevel>0){
                    RegimentVeterancy veteran=new RegimentVeterancy();
                    veteran.level=saved.soldier().veteranLevel;veteran.apply(warrior,-1);
                }
            }
            KingdomMobAllegiance.markOwnerRealm(level.getServer(),warrior,claimOwner);
            warrior.getPersistentData().putUUID("BannerClaimGarrisonOwner", claimOwner);
            warrior.getPersistentData().putString("BannerClaimGarrisonBreach", garrisonBreachKey(breach));
            warrior.getPersistentData().putString("BannerClaimGarrisonClaim", garrisonClaimKey(claim));
            warrior.addTag("bannerclaim_garrison");
            warrior.addTag(garrisonDefenderTag(claim));
            level.addFreshEntity(warrior);
        }
    }

    private static boolean activeIntrigue(Map<String,IntrigueEffect> map, Claim claim, UUID attacker, MinecraftServer server) {
        IntrigueEffect effect = map.get(intrigueKey(claim));
        return effect != null && effect.until > System.currentTimeMillis() && DiplomacyManager.sameKingdom(server, effect.actor, attacker);
    }

    private static void spawnRebelMilitia(ServerLevel level, Breach breach, UUID attacker) {
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("hundred_years_war", "militia"));
        if (type.isEmpty()) return;
        java.util.Random random = new java.util.Random();
        for (int i=0; i<5; i++) {
            Entity militia = type.get().create(level);
            if (militia == null) continue;
            int x=(breach.chunkX<<4)+2+random.nextInt(12), z=(breach.chunkZ<<4)+2+random.nextInt(12);
            int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            militia.moveTo(x+0.5,y,z+0.5,random.nextFloat()*360F,0F);
            if (militia instanceof net.minecraft.world.entity.TamableAnimal tameable) {
                tameable.setOwnerUUID(attacker); tameable.setTame(true,true);
            } else try { militia.getClass().getMethod("setOwnerUUID",UUID.class).invoke(militia,attacker); }
            catch (ReflectiveOperationException ignored) { }
            KingdomMobAllegiance.markOwnerRealm(level.getServer(),militia,attacker);
            militia.getPersistentData().putString("BannerClaimGarrisonBreach",garrisonBreachKey(breach));
            militia.addTag("bannerclaim_rebel_militia");
            level.addFreshEntity(militia);
        }
    }

    // A unique flag-position key prevents warriors from another siege chunk being removed.
    private static String garrisonBreachKey(Breach breach) {
        return breach.dimension + "|" + breach.flagX + "|" + breach.flagY + "|" + breach.flagZ;
    }

    // The readable prefix is for admin identification; coordinates ensure identical claim
    // names cannot cause another Holding's defenders to be removed.
    private static String garrisonClaimKey(Claim claim) {
        return claim.dimension + "|" + claim.x + "|" + claim.y + "|" + claim.z;
    }

    private static String garrisonDefenderTag(Claim claim) {
        String readable = claim.name.replaceAll("[^A-Za-z0-9_]", "");
        if (readable.length() > 24) readable = readable.substring(0, 24);
        return "defender" + readable + "_" + Integer.toUnsignedString(garrisonClaimKey(claim).hashCode(), 36);
    }

    private static void despawnGarrison(ServerLevel level, Breach breach) {
        String key = garrisonBreachKey(breach);
        // Search all loaded entities in the dimension, not just the raid chunk.
        for (Entity entity : level.getAllEntities()) {
            if (key.equals(entity.getPersistentData().getString("BannerClaimGarrisonBreach"))) entity.discard();
        }
    }

    private static void despawnGarrisonsForClaim(MinecraftServer server, Claim claim) {
        String key = garrisonClaimKey(claim);
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (key.equals(entity.getPersistentData().getString("BannerClaimGarrisonClaim"))) entity.discard();
            }
        }
    }

    // Join/leave events include disk reloads, so cleanup need only visit our own defenders.
    private static final Map<ServerLevel,Set<UUID>> LOADED_GARRISONS = new HashMap<>();

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public void onGarrisonJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if(event.getLevel() instanceof ServerLevel level
                && event.getEntity().getTags().contains("bannerclaim_garrison"))
            LOADED_GARRISONS.computeIfAbsent(level,key->new HashSet<>()).add(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onGarrisonLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        if(event.getLevel() instanceof ServerLevel level) {
            Set<UUID> ids=LOADED_GARRISONS.get(level);
            if(ids!=null)ids.remove(event.getEntity().getUUID());
        }
    }

    // Handles warriors that walked away from their original chunk, as well as warriors
    // reloaded from disk after a siege finished while their chunk was unloaded.
    private static void cleanupEndedGarrisonDefenders(MinecraftServer server) {
        if(LOADED_GARRISONS.values().stream().allMatch(Set::isEmpty))return;
        ClaimData state = data(server.overworld());
        java.util.Set<String> active = new java.util.HashSet<>();
        for (Breach breach : state.breaches) {
            if (!breach.resolved && "RAID".equals(breach.mode)) active.add(garrisonBreachKey(breach));
        }
        for (ServerLevel level : server.getAllLevels()) {
            Set<UUID> ids=LOADED_GARRISONS.get(level);
            if(ids==null)continue;
            // Discard fires a leave event which removes this UUID from the live set.
            for (UUID id : List.copyOf(ids)) {
                Entity entity=level.getEntity(id);
                if(entity==null){ids.remove(id);continue;}
                String key = entity.getPersistentData().getString("BannerClaimGarrisonBreach");
                if (!key.isEmpty() && !active.contains(key)) entity.discard();
            }
        }
    }

    private static boolean sabotageBonus(ClaimData state, Claim target, UUID attacker, net.minecraft.server.MinecraftServer server) {
        IntrigueEffect effect = state.sabotages.get(intrigueKey(target));
        return effect != null && effect.until > System.currentTimeMillis() && DiplomacyManager.sameKingdom(
            // The siege attacker must belong to the same kingdom as the saboteur.
            server, effect.actor, attacker);
    }
    /** Defensive Works require actual additional banner control, not a cosmetic stat. */
    private static int siegeThreshold(Claim hold){
        return (hold.fortifications?200:100)+15*hold.infrastructure.effect("fortification");
    }

    private static void accrueIncome(ServerLevel level, ClaimData state, Claim c) {
        // Fixed six-hour UTC cycles. Admin POIs only produce resources after being vassalized.
        long now = System.currentTimeMillis();
        long currentCycle = now - Math.floorMod(now, INCOME_INTERVAL_MS);
        if (c.lastIncomeMillis <= 0) c.lastIncomeMillis = currentCycle;
        long lastCycle = c.lastIncomeMillis - Math.floorMod(c.lastIncomeMillis, INCOME_INTERVAL_MS);
        long elapsedCycles = Math.max(0L, (currentCycle - lastCycle) / INCOME_INTERVAL_MS);
        if (elapsedCycles <= 0) { c.lastIncomeMillis = lastCycle; return; }
        long payableCycles = Math.min(elapsedCycles, MAX_STORED_INCOME_CYCLES);
        if (c.adminPoi) {
            if (c.liege != null) {
                for (var output : c.resourceOutputs.entrySet()) {
                    long produced = payableCycles * (long) output.getValue();
                    IntrigueEffect contaminated = state.contamination.get(intrigueKey(c));
                    if (contaminated != null && contaminated.until > System.currentTimeMillis()) {
                        produced -= output.getValue() / 2L;
                        state.contamination.remove(intrigueKey(c));
                    }
                    long diverted = 0;
                    IntrigueEffect embargo = state.embargoes.get(intrigueKey(c));
                    if (embargo != null && embargo.until > lastCycle) {
                        long activeCycles = 0;
                        for (long tick = currentCycle - payableCycles * INCOME_INTERVAL_MS + INCOME_INTERVAL_MS; tick <= currentCycle; tick += INCOME_INTERVAL_MS) {
                            if (tick <= embargo.until && tick > embargo.start) activeCycles++;
                        }
                        diverted = activeCycles * output.getValue() / 4L;
                        // Credit the initiating kingdom's first resource treasury (an Estate), if one exists.
                        boolean delivered = false;
                        for (Claim recipient : state.claims) {
                            if (recipient != c && recipient.adminPoi && recipient.liege != null && DiplomacyManager.ownsHolding(
                                    level.getServer(), embargo.actor, recipient.liege != null ? recipient.liege : recipient.owner)) {
                                recipient.resourceBalances.merge(output.getKey(),diverted,Long::sum);
                                delivered = true;
                                break;
                            }
                        }
                        if (!delivered) diverted = 0;
                    }
                    c.resourceBalances.merge(output.getKey(), (c.administration ? produced + (produced + 4L) / 5L : produced) - diverted, Long::sum);
                }
            }
        } else {
            long incomePerCycle=c.infrastructure.effect("income");
            long infrastructureGross=incomePerCycle*payableCycles;
            IntrigueEffect contaminated=state.contamination.get(intrigueKey(c));
            if(incomePerCycle>0&&contaminated!=null&&contaminated.until>System.currentTimeMillis()){
                infrastructureGross-=incomePerCycle/2;
                state.contamination.remove(intrigueKey(c));
            }
            // Player-owned garrisons pay the same per-ten-soldier baseline as
            // NPC garrisons; Garrison Quarters/Siege Stores reduce the actual bill.
            long guarded=PlayerHoldingConstruction.stationedStrength(level.getServer(),c.dimension,c.x,c.z);
            long effectiveGuarded=guarded*(100-Math.min(65,c.infrastructure.effect("garrisonUpkeepDiscount")))/100;
            long guardUpkeep=(effectiveGuarded+9)/10*payableCycles;
            long maintenance=(long)(c.infrastructure.maintenance()*(100-Math.min(65,c.infrastructure.effect("adminPercent")))/100+
                (GreatWorks164.at(level.getServer(),c.dimension,c.x,c.z).isEmpty()?0:GreatWorks164.UPKEEP))
                *payableCycles+guardUpkeep;
            // Credit production before charging upkeep so productive buildings
            // can fund themselves on their first cycle.
            long payout=c.administration ? infrastructureGross+(infrastructureGross+4L)/5L : infrastructureGross;
            long result=DiplomacyManager.playerRevenue(level.getServer(),c.owner,payout);
            c.balance=Math.max(0,c.balance+result-maintenance);
            // The same growth and charter values as NPC holdings apply to
            // player infrastructure, on the existing player economic clock.
            long milli=payableCycles*Math.max(0,1000+c.infrastructure.effect("growthMilli"))
                +c.infrastructureGrowthMilli;
            c.infrastructureGrowth=Math.min(100000,c.infrastructureGrowth+(int)(milli/1000));
            c.infrastructureGrowthMilli=(int)(milli%1000);
        }
        c.lastIncomeMillis = currentCycle;
        state.setDirty();
    }

    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (protectedFrom(data(level), level, event.getPos(), event.getEntity())) event.setCanceled(true);
    }

    private static boolean hasOngoingSiege(ClaimData data, Claim claim) {
        for (Breach breach : data.breaches) {
            if (!breach.resolved
                    && breach.dimension.equals(claim.dimension)
                    && breach.claimX == claim.x && breach.claimY == claim.y && breach.claimZ == claim.z) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ClaimData data = data(level);
        Iterator<BlockPos> it = event.getAffectedBlocks().iterator();
        while (it.hasNext()) {
            BlockPos pos = it.next();
            Claim core = findClaimByCore(data, level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ());
            if (core != null) {
                it.remove();
                continue;
            }
            Claim claim = findClaim(data, level, pos);
            // During an active siege, explosions may damage blocks anywhere inside
            // the besieged claim, not only in chunks already secured by attackers.
            // Outside a siege, normal claim protection still filters the blast.
            if (claim != null && !hasOngoingSiege(data, claim) && !chunkBreached(data, level, claim, pos)) it.remove();
        }
        // Only flags which remain in the final affected-block list can be destroyed by this explosion.
        List<BlockPos> affected = new ArrayList<>(event.getAffectedBlocks());
        boolean changed = data.breaches.removeIf(b -> b.dimension.equals(level.dimension().location().toString()) && affected.contains(new BlockPos(b.flagX, b.flagY, b.flagZ)));
        if (changed) data.setDirty();
        boolean claimsChanged = data.claims.removeIf(c -> c.dimension.equals(level.dimension().location().toString()) && affected.contains(new BlockPos(c.x, c.y, c.z)));
        if (claimsChanged) {
            data.breaches.removeIf(b -> data.claims.stream().noneMatch(c -> c.dimension.equals(b.dimension) && c.x == b.claimX && c.y == b.claimY && c.z == b.claimZ));
            data.setDirty();
        }
    }

    private static boolean hasCampaignBreaches(ClaimData data, Claim claim) {
        return data.breaches.stream().anyMatch(b -> b.dimension.equals(claim.dimension)
                && b.claimX == claim.x && b.claimY == claim.y && b.claimZ == claim.z
                && (!b.resolved || b.mapPathVisible));
    }

    /** Only the breach nearest the claim core can be reclaimed; defenders work outward from the deepest advance. */
    private static boolean isInnermostBreach(ClaimData data, Claim claim, Breach candidate) {
        if (claim == null) return false;
        int coreChunkX = claim.x >> 4;
        int coreChunkZ = claim.z >> 4;
        int candidateDistance = Math.abs(candidate.chunkX - coreChunkX) + Math.abs(candidate.chunkZ - coreChunkZ);
        for (Breach other : data.breaches) {
            if (other == candidate || !other.dimension.equals(candidate.dimension)
                    || other.claimX != candidate.claimX || other.claimY != candidate.claimY || other.claimZ != candidate.claimZ
                    || (!other.resolved && !other.mapPathVisible)) continue;
            int otherDistance = Math.abs(other.chunkX - coreChunkX) + Math.abs(other.chunkZ - coreChunkZ);
            // All breached chunks at the same nearest distance are equally eligible.
            if (otherDistance < candidateDistance) return false;
        }
        return true;
    }

    private static void finishRepelledSiege(ClaimData data, ServerLevel level, Claim claim, Breach lastBreach) {
        long now = System.currentTimeMillis();
        long claimCooldown = isFastTestMode(lastBreach.attacker) ? TEST_SIEGE_COOLDOWN_MS : SIEGE_COOLDOWN_MS;
        claim.siegeCooldownUntilMillis = now + claimCooldown;
        if (!isFastTestMode(lastBreach.attacker)) {
            data.siegeAttackerCooldowns.put(lastBreach.attacker, now + PLAYER_SIEGE_COOLDOWN_MS);
            playerMessage(level.getServer(), lastBreach.attacker, "Your siege was repelled. You must wait six hours before starting another siege.");
        }
        playerMessage(level.getServer(), lastBreach.attacker, claim.name + " is protected from new sieges for "
                + (claimCooldown == TEST_SIEGE_COOLDOWN_MS ? "10 seconds (testing mode)." : "six hours."));
        String attackerName = playerName(level.getServer(), lastBreach.attacker);
        String result = lastBreach.mode.equals("REBEL")
                ? claim.name + "'s defenders have repelled the rebellion!"
                : claim.name + "'s defenders have repelled " + attackerName + "'s raid!";
        broadcastAnnouncement(level.getServer(), "Defenders win: ", result);
        removeSiegeDisplaysForClaim(data, level.getServer(), claim);
        clearSiegeMapPath(data, claim);
        data.setDirty();
    }



    private static boolean isNpcClaimOwner(MinecraftServer server, UUID owner) {
        for (NpcKingdomManager.Kingdom npc : NpcKingdomManager.state(server).kingdoms.values())
            if (owner.equals(npcOwnerId(npc.name))) return true;
        return false;
    }

    private static ClaimMapSyncPayload.MapClaim mapClaimForOverlay(MinecraftServer server, ServerPlayer viewer, Claim c,
            int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ) {
        String ownerName = c.adminPoi && UNOWNED_ADMIN_UUID.equals(c.owner) ? "Unowned" : claimOwnerName(server, c.owner);
        // Resolve NPC owners from persistent kingdom identities, including existing v0.2 claims.
        if (!c.adminPoi) {
            for (NpcKingdomManager.Kingdom npc : NpcKingdomManager.state(server).kingdoms.values()) {
                if (c.owner.equals(npcOwnerId(npc.name))) {
                    ownerName = "NPC Kingdom: " + npc.name;
                    break;
                }
            }
        }
        String liegeName = c.liege == null ? "" : playerName(server, c.liege);
        String outputs = c.resourceOutputs.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .reduce((a, b) -> a + ";" + b).orElse("");
        String storedOutputs = c.resourceBalances.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .reduce((a, b) -> a + ";" + b).orElse("");
        boolean canSeeMoney = viewer.getUUID().equals(c.owner) || viewer.getUUID().equals(c.liege);
        return new ClaimMapSyncPayload.MapClaim(c.dimension, npcHoldingDisplayName(server,c), minChunkX, maxChunkX,
                minChunkZ, maxChunkZ, c.adminPoi, ownerName, liegeName, c.liege != null,
                outputs, canSeeMoney ? c.balance : -1L, canSeeMoney ? storedOutputs : "Private", c.x, c.y, c.z,
                c.liege != null && DiplomacyManager.ownsHolding(server, viewer.getUUID(), c.liege),
                NpcKingdomManager.mapHoldingInfo(server,c.dimension,c.x,c.z)+
                    (c.adminPoi||c.infrastructure.buildings().isEmpty()?"":
                        " | "+c.infrastructure.summary())+
                    (GreatWorks164.at(server,c.dimension,c.x,c.z).isEmpty()?"":
                    " | Great Work: "+GreatWorks164.at(server,c.dimension,c.x,c.z)));
    }

    /** Only deliver holdings the viewer owns, has discovered, or is currently scouting.
     * Server-side filtering prevents an undiscovered map region from leaking
     * into the client-side Xaero overlay. Reveal All remains operator-only. */
    static void sendMapSnapshot(ServerPlayer player) {
        MinecraftServer server=player.server;
            ClaimData mapData = data(server.overworld());
            List<ClaimMapSyncPayload.SiegeChunk> siegeChunks = new ArrayList<>();
            // Any remaining breach record keeps the campaign visible, even if the active
            // flag was just repelled and defenders are walking back to reclaim orange chunks.
            for (Breach breach : mapData.breaches) {
                if (breach.resolved) {
                    if (breach.mapPathVisible) {
                        siegeChunks.add(new ClaimMapSyncPayload.SiegeChunk(
                                breach.dimension, breach.chunkX, breach.chunkZ, true));
                    }
                    continue;
                }
                ServerLevel siegeLevel = server.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                        ResourceLocation.parse(breach.dimension)));
                if (siegeLevel == null) continue;
                BlockPos flag = new BlockPos(breach.flagX, breach.flagY, breach.flagZ);
                if (!siegeLevel.hasChunkAt(flag) || !isRedBanner(siegeLevel.getBlockState(flag))) continue;
                siegeChunks.add(new ClaimMapSyncPayload.SiegeChunk(breach.dimension, breach.chunkX, breach.chunkZ, false));
            }
        java.util.List<HoldingMapVisibility.Observer> observers=PatrolManager.holdingObservers(player);
        // Border outworks, informants and frontier roads actually extend the
        // discovery radius from *owned* holdings, without revealing private
        // information belonging to unrelated kingdoms.
        for(Claim c:mapData.claims){
            if(c.adminPoi||!DiplomacyManager.ownsHolding(server,player.getUUID(),c.owner))continue;
            int radius=c.infrastructure.effect("defenseRadius");
            if(radius>0)observers.add(new HoldingMapVisibility.Observer(c.dimension,c.x,c.z,radius));
        }
        HoldingDiscoveryData discoveries=HoldingDiscoveryData.get(server);
        boolean reveal=PatrolManager.revealAllHoldings(player);
        List<ClaimMapSyncPayload.MapClaim> mapClaims=new ArrayList<>();
        for (Claim c : mapData.claims) {
            boolean own=(!c.adminPoi || !UNOWNED_ADMIN_UUID.equals(c.owner))
                && (DiplomacyManager.ownsHolding(server,player.getUUID(),c.owner)
                    || (c.liege!=null && DiplomacyManager.ownsHolding(server,player.getUUID(),c.liege)));
            boolean publicPoi=c.adminPoi && UNOWNED_ADMIN_UUID.equals(c.owner);
            // Detect the nearest point on the holding's footprint, not only its
            // center; this matters for wide 6/9/12-chunk player kingdom claims.
            int seenMinX=c.sizeChunks>0?minChunkX(c)*16:c.x-LEGACY_RADIUS;
            int seenMaxX=c.sizeChunks>0?maxChunkX(c)*16+15:c.x+LEGACY_RADIUS;
            int seenMinZ=c.sizeChunks>0?minChunkZ(c)*16:c.z-LEGACY_RADIUS;
            int seenMaxZ=c.sizeChunks>0?maxChunkZ(c)*16+15:c.z+LEGACY_RADIUS;
            if (!own && !publicPoi && !reveal && !discoveries.knowsOrDetects(
                    player.getUUID(),c.dimension,c.x,c.z,
                    HoldingMapVisibility.detectsArea(observers,c.dimension,
                        seenMinX,seenMaxX,seenMinZ,seenMaxZ))) continue;
            if (c.sizeChunks > 0)
                mapClaims.add(mapClaimForOverlay(server,player,c,minChunkX(c),maxChunkX(c),minChunkZ(c),maxChunkZ(c)));
            else
                mapClaims.add(mapClaimForOverlay(server,player,c,
                    (c.x-LEGACY_RADIUS)>>4,(c.x+LEGACY_RADIUS)>>4,
                    (c.z-LEGACY_RADIUS)>>4,(c.z+LEGACY_RADIUS)>>4));
        }
        NpcKingdomManager.addPendingMapClaims(server,player,observers,reveal,mapClaims);
        // A siege outline must not reveal the location of an unknown holding.
        List<ClaimMapSyncPayload.SiegeChunk> visibleSiegeChunks=new ArrayList<>();
        for (ClaimMapSyncPayload.SiegeChunk chunk : siegeChunks) {
            boolean visible=false;
            for (ClaimMapSyncPayload.MapClaim claim : mapClaims) {
                if (claim.dimension().equals(chunk.dimension())
                    && chunk.chunkX()>=claim.minChunkX() && chunk.chunkX()<=claim.maxChunkX()
                    && chunk.chunkZ()>=claim.minChunkZ() && chunk.chunkZ()<=claim.maxChunkZ()) {
                    visible=true;break;
                }
            }
            if (visible) visibleSiegeChunks.add(chunk);
        }
        ClaimMapNetwork.sendSnapshot(player,new ClaimMapSyncPayload(mapClaims,visibleSiegeChunks));
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long gameTime = server.overworld().getGameTime();
        if (gameTime % 20L == 0L) cleanupEndedGarrisonDefenders(server);
        // Send periodically; Reveal All also requests a snapshot immediately.
        if (gameTime % 100L == 0L)
            for (ServerPlayer viewer : server.getPlayerList().getPlayers()) sendMapSnapshot(viewer);
        Iterator<java.util.Map.Entry<UUID, PendingClaim>> pendingIterator = PENDING_CLAIMS.entrySet().iterator();
        while (pendingIterator.hasNext()) {
            java.util.Map.Entry<UUID, PendingClaim> entry = pendingIterator.next();
            if (gameTime >= entry.getValue().expiresAtGameTick) {
                ServerPlayer pendingPlayer = server.getPlayerList().getPlayer(entry.getKey());
                if (pendingPlayer != null) {
                    pendingPlayer.displayClientMessage(Component.literal("Claim naming timed out after 30 seconds. No claim was created, and no emeralds or banner were consumed."), false);
                }
                pendingIterator.remove();
            }
        }
        ClaimData data = data(server.overworld());
        // Periodically remove only our own orphaned siege HUD armor stands.
        if (gameTime % 100L == 0L) {
            for (ServerLevel cleanupLevel : server.getAllLevels()) cleanupOrphanSiegeDisplays(data, cleanupLevel);
        }
        boolean changed = false;
        for (ServerLevel level : server.getAllLevels()) {
            String dim = level.dimension().location().toString();
            for (ServerPlayer player : level.players()) {
                Claim current = findClaim(data, level, player.blockPosition());
                String currentKey = current == null ? "" : current.dimension + ":" + current.x + ":" + current.y + ":" + current.z;
                String previousKey = LAST_ENTERED_CLAIM.getOrDefault(player.getUUID(), "");
                if (!currentKey.equals(previousKey)) {
                    if (current == null) LAST_ENTERED_CLAIM.remove(player.getUUID());
                    else {
                        LAST_ENTERED_CLAIM.put(player.getUUID(), currentKey);
                        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 10));
                        player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(current.name)));
                        // Alert the claim owner once when another player crosses into their territory.
                        UUID alertRecipient = current.adminPoi ? current.liege : current.owner;
                        if (alertRecipient != null && !alertRecipient.equals(player.getUUID())) {
                            ServerPlayer owner = server.getPlayerList().getPlayer(alertRecipient);
                            if (owner != null) {
                                String alertKey = current.dimension + ":" + current.x + ":" + current.z + ":" + player.getUUID();
                                long now = System.currentTimeMillis();
                                if (!current.extraUpgrades.contains("border_watch") || now - BORDER_WATCH_ALERTS.getOrDefault(alertKey, 0L) >= 300000L) {
                                    owner.displayClientMessage(Component.literal(player.getGameProfile().getName()
                                        + " has entered your claim, " + current.name + "."), false);
                                    BORDER_WATCH_ALERTS.put(alertKey, now);
                                }
                            }
                        }
                    }
                }
                if (player.tickCount % 10 == 0) renderNearbyClaimBorders(data, level, player);
            }
            Iterator<Claim> claims = data.claims.iterator();
            while (claims.hasNext()) {
                Claim c = claims.next();
                if (c.dimension.equals(dim)) {
                    BlockPos core = new BlockPos(c.x, c.y, c.z);
                    // NPC holdings are authoritative virtual claims. A missing physical core is
                    // repaired by NpcKingdomManager, not interpreted as a deleted holding.
                    // This also protects new claims registered at temporary Y=0.
                    if (level.hasChunkAt(core) && !isWhiteBanner(level.getBlockState(core))
                            && !NpcKingdomManager.isRegisteredNpcTerritory(server,c.dimension,c.x,c.z,c.owner)) {
                        despawnGarrisonsForClaim(server, c);
                        claims.remove();
                        data.breaches.removeIf(b -> b.dimension.equals(c.dimension) && b.claimX == c.x && b.claimY == c.y && b.claimZ == c.z);
                        changed = true;
                    }
                }
            }
            Iterator<Breach> breaches = data.breaches.iterator();
            while (breaches.hasNext()) {
                Breach b = breaches.next();
                if (!b.dimension.equals(dim)) continue;
                if(b.npcSiege){
                    NpcKingdomManager.Territory siegeHolding=null;
                    for(NpcKingdomManager.Kingdom kingdom:NpcKingdomManager.state(server).kingdoms.values())
                        for(NpcKingdomManager.Territory holding:kingdom.territories)
                            if(holding.dimension.equals(b.dimension)&&holding.x==b.claimX
                                &&holding.y==b.claimY&&holding.z==b.claimZ)siegeHolding=holding;
                    if(siegeHolding==null || siegeHolding.npcSiegeAttacker.isEmpty()){
                        BlockPos stale=new BlockPos(b.flagX,b.flagY,b.flagZ);
                        if(!level.hasChunkAt(stale))continue; // Revisit on load, no orphan flags.
                        if(isRedBanner(level.getBlockState(stale)))
                            level.setBlock(stale,Blocks.AIR.defaultBlockState(),3);
                        removeSiegeDisplay(level,b);breaches.remove();changed=true;continue;
                    }
                    if(!NpcKingdomManager.npcSiegePhysical(server,siegeHolding))continue;
                }
                BlockPos flag = new BlockPos(b.flagX, b.flagY, b.flagZ);
                boolean flagLoaded = level.hasChunkAt(flag);
                // Unloaded chunks are NOT destroyed banners. Keep their saved siege
                // state intact and resume processing when the chunk loads again.
                if (!flagLoaded) continue;
                boolean flagExists = isRedBanner(level.getBlockState(flag));
                if (!flagExists && !b.resolved) {
                    if(b.npcSiege)npcFlagReclaimed(server,b,findClaimByCore(data,b.dimension,b.claimX,b.claimY,b.claimZ));
                    despawnGarrison(level, b);
                    removeSiegeDisplay(level, b);
                    breaches.remove();
                    changed = true;
                    continue;
                }
                if (!flagExists) {
                    removeSiegeDisplay(level, b);
                    continue;
                }
                if (b.resolved) {
                    Claim securedClaim = findClaimByCore(data, b.dimension, b.claimX, b.claimY, b.claimZ);
                    // Older secured NPC banners are visual milestones. They must not
                    // drag the live active-stage progress backwards each tick.
                    if(b.npcSiege && securedClaim!=null){
                        int index=npcStageIndex(securedClaim,b.chunkX,b.chunkZ);
                        int latest=0;
                        for(NpcKingdomManager.Kingdom kingdom:NpcKingdomManager.state(server).kingdoms.values())
                            for(NpcKingdomManager.Territory hold:kingdom.territories)
                                if(hold.dimension.equals(b.dimension)&&hold.x==b.claimX&&hold.z==b.claimZ)
                                    latest=hold.npcSiegeProgress/100;
                        if(index<latest)continue;
                    }
                    if (securedClaim != null && b.mapPathVisible && isInnermostBreach(data, securedClaim, b)
                            && level.getGameTime() % 20L == 0L) {
                        int[] forces = countSiegeForces(level, b, securedClaim);
                        int attackers = forces[0];
                        int defenders = forces[1];
                        boolean fastTest = isFastTestMode(b.attacker);
                        int step = fastTest ? 20 : 2;
                        // A secured breach is a contested reverse-control objective. Defenders
                        // push its meter down from 100% to 0%, but attackers can push it back up
                        // whenever they regain control of the innermost breach. The banner can
                        // only be broken by defenders at 0%, and the sides can fight over it
                        // until one side actually removes the flag.
                        if (attackers > defenders) b.progress = Math.min(siegeThreshold(securedClaim), b.progress + step);
                        else if (defenders > attackers) b.progress = Math.max(0, b.progress - step);
                        if (defenders == attackers) { b.controlSide = 0; b.controlRemainder = 0; }
                        else if (defenders > attackers) b.controlSide = -1;
                        else if (attackers > defenders) b.controlSide = 1;
                        b.lastControlTick = level.getGameTime();
                        if(b.npcSiege)syncNpcFlagProgress(server,b,securedClaim);
                        changed = true;
                        updateSiegeDisplay(level, b, attackers, defenders);
                    } else if (level.getGameTime() % 10L == 0L) {
                        // Keep the display based on actual nearby forces even when this flag
                        // is waiting for a nearer breach to be reclaimed. Passing 0,0 here
                        // caused NO FORCES to flash while the meter was merely paused.
                        Claim displayClaim = findClaimByCore(data, b.dimension, b.claimX, b.claimY, b.claimZ);
                        if (displayClaim != null && b.mapPathVisible) {
                            int[] forces = countSiegeForces(level, b, displayClaim);
                            updateSiegeDisplay(level, b, forces[0], forces[1]);
                        } else {
                            updateSiegeDisplay(level, b, 0, 0);
                        }
                    }
                    continue;
                }
                if (level.getGameTime() % 20L == 0L) {
                    Claim attacked = findClaimByCore(data, b.dimension, b.claimX, b.claimY, b.claimZ);
                    if (attacked == null) {
                        removeSiegeDisplay(level, b);
                        breaches.remove();
                        changed = true;
                        continue;
                    }
                    if (b.mode.equals("RAID")) applySiegeUpgradeEffects(level, b, attacked);
                    int[] forces = countSiegeForces(level, b, attacked);
                    int attackers = forces[0];
                    int defenders = forces[1];
                    boolean fastTest = isFastTestMode(b.attacker);
                    boolean slowRebellion = b.mode.equals("REBEL") && isEdgeChunk(attacked, b.chunkX, b.chunkZ) && !fastTest;
                    int step = fastTest ? 20 : 2;
                    if (slowRebellion) {
                        // Rebellion is a prolonged border uprising: one control point per three seconds.
                        // That makes a full 100-point meter take five minutes of sustained control.
                        if (attackers > defenders) {
                            if (b.controlSide != 1) { b.controlSide = 1; b.controlRemainder = 0; }
                            if (++b.controlRemainder >= 3) { b.progress = Math.min(siegeThreshold(attacked), b.progress + 1); b.controlRemainder = 0; }
                        } else if (defenders > attackers) {
                            if (b.controlSide != -1) { b.controlSide = -1; b.controlRemainder = 0; }
                            if (++b.controlRemainder >= 3) { b.progress = Math.max(0, b.progress - 1); b.controlRemainder = 0; }
                        } else {
                            b.controlSide = 0;
                            b.controlRemainder = 0;
                        }
                    } else {
                        if (attackers > defenders) {
                            int gain = step;
                            if (sabotageBonus(data, attacked, b.attacker, level.getServer())) {
                                gain += step / 4;
                                b.sabotageRemainder += step % 4;
                                if (b.sabotageRemainder >= 4) { gain++; b.sabotageRemainder -= 4; }
                            }
                            b.progress = Math.min(siegeThreshold(attacked), b.progress + gain);
                        }
                        else if (defenders > attackers) b.progress = Math.max(0, b.progress - step);
                        if (attackers == defenders) { b.controlSide = 0; b.controlRemainder = 0; }
                    }
                    b.lastControlTick = level.getGameTime();
                    if(b.npcSiege)syncNpcFlagProgress(server,b,attacked);
                    changed = true;
                    updateSiegeDisplay(level, b, attackers, defenders);
                    if (b.progress >= (siegeThreshold(attacked))) {
                        b.progress = siegeThreshold(attacked);
                        changed = true;
                        boolean coreChunk = b.chunkX == (attacked.x >> 4) && b.chunkZ == (attacked.z >> 4);
                        boolean rebellionBorder = b.mode.equals("REBEL") && isEdgeChunk(attacked, b.chunkX, b.chunkZ);
                        boolean siegeSucceeded = false;
                        if(b.npcSiege){
                            syncNpcFlagProgress(server,b,attacked);
                            if(coreChunk){
                                // The NPC hold transfer must use the kingdom capture routine,
                                // never the player raid's vassalization path.
                                NpcKingdomManager.finishPhysicalNpcSiege(server,b.dimension,b.claimX,b.claimZ,
                                    npcKingdomFromOwner(server,b.attacker));
                            }else{
                                b.resolved=true;b.mapPathVisible=true;
                            }
                            data.setDirty();
                            continue;
                        }
                        if (rebellionBorder) {
                            if (b.targetClaim != null && b.targetClaim.liege != null && b.targetClaim.liege.equals(attacked.owner)) {
                                b.resolved = true;
                                b.targetClaim.liege = null;
                                siegeSucceeded = true;
                                playerMessage(server, b.attacker, "Rebellion succeeded: " + b.targetClaim.name + " is independent. " + attacked.name + " remains under its current ownership.");
                                broadcastAnnouncement(server, "Rebellion victory: ",
                                        b.targetClaim.name + " has won its independence from " + attacked.name + "!");
                            } else {
                                b.resolved = true;
                                playerMessage(server, b.attacker, "The border uprising held for five minutes, but the selected vassal is not under this claim owner's authority.");
                                broadcastAnnouncement(server, "Defenders win: ",
                                        "The rebellion against " + attacked.name + " has failed!");
                            }
                        } else if (!coreChunk) {
                            b.resolved = true;
                            b.mapPathVisible = true;
                            playerMessage(server, b.attacker, "Siege zone secured: chunk breached. You may advance to an adjacent chunk.");
                        } else {
                            if (b.mode.equals("RAID")&&isNpcClaimOwner(server,attacked.owner)) {
                                b.resolved=true;
                                if(stagePlayerNpcConquest(data,server,b.attacker,attacked)){
                                    siegeSucceeded=true;
                                    playerMessage(server,b.attacker,"Victory: "+attacked.name+
                                        " is secured. Open Ledger > War Council to choose ANNEX, SACK or RAZE, "+
                                        "or use /realmforgeconquest annex|sack|raze.");
                                }else{
                                    playerMessage(server,b.attacker,
                                        "Cannot issue conquest rights for this NPC capital or an already-claimed victory.");
                                }
                            } else if (b.mode.equals("RAID") && (attacked.adminPoi || !attacked.owner.equals(b.attacker) || TEST_MODE_PLAYERS.contains(b.attacker))) {
                                b.resolved = true;
                                attacked.liege = b.attacker;
                                // Successful vassalization strips purchased upgrades; stored scrolls remain
                                // on the Holding until its owner retrieves them through a future recovery flow.
                                attacked.garrison = false;
                                attacked.fortifications = false;
                                attacked.administration = false;
                                attacked.bulwark = false;
                                attacked.extraUpgrades.clear();
                                siegeSucceeded = true;
                                playerMessage(server, b.attacker, "Victory: " + attacked.name + " is now your vassal. Its owner keeps the land.");
                                broadcastAnnouncement(server, "Raid victory: ",
                                        playerName(server, b.attacker) + " has vassalized " + attacked.name + "!");
                            } else {
                                b.resolved = true;
                                playerMessage(server, b.attacker, "The core zone is secured, but this siege mode/target does not satisfy the capture conditions.");
                                broadcastAnnouncement(server, "Defenders win: ",
                                        attacked.name + "'s defenders have held their claim!");
                            }
                        }
                        // The flag's control meter has reached breach completion.
                        // Remove only the five garrison troops tied to this flag.
                        if (b.resolved) despawnGarrison(level, b);
                        if (siegeSucceeded) {
                            // Vassalization is a kingdom event, not a personal kill or an outright land transfer.
                            if (!TEST_MODE_PLAYERS.contains(b.attacker) && b.mode.equals("RAID") && coreChunk && !isNpcClaimOwner(server,attacked.owner))
                                KingdomDistinctions.record(server,DiplomacyManager.kingdomForOwner(server,b.attacker),"VASSAL_GAIN");
                            // Cooldown begins when the overall raid/rebellion succeeds, not when each flag is placed.
                            if (!isFastTestMode(b.attacker)) {
                                data.siegeAttackerCooldowns.put(b.attacker, System.currentTimeMillis() + PLAYER_SIEGE_COOLDOWN_MS);
                                playerMessage(server, b.attacker, "Your siege succeeded. You must wait six hours before starting another raid or rebellion.");
                            }
                            long cooldown = isFastTestMode(b.attacker) ? TEST_SIEGE_COOLDOWN_MS : SIEGE_COOLDOWN_MS;
                            attacked.siegeCooldownUntilMillis = System.currentTimeMillis() + cooldown;
                            removeRedFlagsInClaim(data, level, attacked);
                            long cooldownMinutes = cooldown / 60_000L;
                            playerMessage(server, b.attacker, attacked.name + " is protected from new sieges for " + (cooldownMinutes > 0 ? cooldownMinutes + " minutes." : (cooldown / 1000L) + " seconds (testing mode)."));
                            playerMessage(server, b.attacker, "All red siege banners in " + attacked.name + " have been removed.");
                        }
                        if (rebellionBorder || coreChunk) {
                            // A raid/rebellion has reached its terminal outcome. Remove all floating
                            // progress displays for this claim so no invisible armor stands are left behind.
                            removeSiegeDisplaysForClaim(data, server, attacked);
                            clearSiegeMapPath(data, attacked);
                        }
                        data.setDirty();
                    }
                } else {
                    // Refresh the floating meter periodically so late-joining nearby players see the current state.
                    if (level.getGameTime() % 10L == 0L) {
                        int[] forces = countSiegeForces(level, b, findClaimByCore(data, b.dimension, b.claimX, b.claimY, b.claimZ));
                        updateSiegeDisplay(level, b, forces[0], forces[1]);
                    }
                }
            }
        }
        if (changed) data.setDirty();
    }

    private static void removeSiegeDisplaysForClaim(ClaimData data, MinecraftServer server, Claim claim) {
        for (Breach breach : data.breaches) {
            if (!breach.dimension.equals(claim.dimension)
                    || breach.claimX != claim.x || breach.claimY != claim.y || breach.claimZ != claim.z
                    || breach.displayId == null) continue;
            for (ServerLevel level : server.getAllLevels()) {
                if (level.dimension().location().toString().equals(breach.dimension)) {
                    removeSiegeDisplay(level, breach);
                    break;
                }
            }
        }
    }

    private static void clearSiegeMapPath(ClaimData data, Claim claim) {
        for (Breach breach : data.breaches) {
            if (breach.dimension.equals(claim.dimension)
                    && breach.claimX == claim.x && breach.claimY == claim.y && breach.claimZ == claim.z) {
                breach.mapPathVisible = false;
            }
        }
    }

    private static void removeRedFlagsInClaim(ClaimData data, ServerLevel level, Claim claim) {
        for (Breach breach : data.breaches) {
            if (!breach.dimension.equals(claim.dimension)
                    || breach.claimX != claim.x || breach.claimY != claim.y || breach.claimZ != claim.z) continue;
            BlockPos flag = new BlockPos(breach.flagX, breach.flagY, breach.flagZ);
            if (level.hasChunkAt(flag) && isRedBanner(level.getBlockState(flag))) {
                level.setBlock(flag, Blocks.AIR.defaultBlockState(), 3);
            }
            despawnGarrison(level, breach);
            removeSiegeDisplay(level, breach);
            // Mark records for cleanup by the normal tick iterator after the flags disappear.
            breach.resolved = false;
            breach.mapPathVisible = false;
        }
    }

    private static int endSiegeForClaim(ClaimData data, MinecraftServer server, Claim claim) {
        int removed = 0;
        Iterator<Breach> iterator = data.breaches.iterator();
        while (iterator.hasNext()) {
            Breach breach = iterator.next();
            if (!breach.dimension.equals(claim.dimension)
                    || breach.claimX != claim.x || breach.claimY != claim.y || breach.claimZ != claim.z) continue;
            ServerLevel level = null;
            for (ServerLevel candidate : server.getAllLevels()) {
                if (candidate.dimension().location().toString().equals(breach.dimension)) {
                    level = candidate;
                    break;
                }
            }
            if (level != null) {
                BlockPos flag = new BlockPos(breach.flagX, breach.flagY, breach.flagZ);
                // Explicit admin cleanup should also handle flags in currently unloaded chunks.
                level.getChunkAt(flag);
                if (isRedBanner(level.getBlockState(flag))) level.setBlock(flag, Blocks.AIR.defaultBlockState(), 3);
                removeSiegeDisplay(level, breach);
            }
            iterator.remove();
            removed++;
        }
        despawnGarrisonsForClaim(server, claim);
        return removed;
    }

    private static int[] countSiegeForces(ServerLevel level, Breach breach, Claim claim) {
        if (claim == null) return new int[]{0, 0};
        BlockPos flag = new BlockPos(breach.flagX, breach.flagY, breach.flagZ);
        // Triple the horizontal and vertical control radius, allowing defenders to hold walls.
        AABB zone = new AABB(flag.getX() - 24.0, flag.getY() - 18.0, flag.getZ() - 24.0,
                flag.getX() + 25.0, flag.getY() + 19.0, flag.getZ() + 25.0);
        int attackers = 0;
        int defenders = 0;
        for (Entity entity : level.getEntitiesOfClass(Entity.class, zone, e -> e.isAlive() && !e.isSpectator())) {
            UUID sideOwner = null;
            int weight;
            if (entity instanceof ServerPlayer sp) {
                sideOwner = sp.getUUID();
                weight = 4;
            } else if (entity instanceof OwnableEntity ownable) {
                sideOwner = ownable.getOwnerUUID();
                if (sideOwner == null) continue;
                weight = 1;
            } else {
                continue;
            }
            boolean defenderAllegiance = claim.owner.equals(sideOwner)
                    || (claim.liege != null && claim.liege.equals(sideOwner))
                    || (breach.npcSiege && DiplomacyManager.alliedOwners(level.getServer(),claim.owner,sideOwner));
            boolean attackerAllegiance = breach.attacker.equals(sideOwner)
                    || (breach.npcSiege && DiplomacyManager.alliedOwners(level.getServer(),breach.attacker,sideOwner));
            boolean testerStillActingAsAttacker = entity instanceof ServerPlayer sp && isTestMode(sp);
            // While test mode is ON, the claim owner can act as a mock attacker.
            // After it is turned OFF, owner/liege allegiance takes precedence so the
            // same player can push the active meter down and reclaim breached chunks.
            if (attackerAllegiance && (testerStillActingAsAttacker || !defenderAllegiance)) {
                attackers += weight;
            } else if (defenderAllegiance) {
                defenders += weight;
            } else if (attackerAllegiance) {
                attackers += weight;
            }
        }
        return new int[]{attackers, defenders};
    }

    private static void updateSiegeDisplay(ServerLevel level, Breach breach, int attackers, int defenders) {
        BlockPos flag = new BlockPos(breach.flagX, breach.flagY, breach.flagZ);
        if (!level.hasChunkAt(flag) || !isRedBanner(level.getBlockState(flag))) return;
        ArmorStand display = null;
        if (breach.displayId != null && level.getEntity(breach.displayId) instanceof ArmorStand existing) display = existing;
        if (display == null) {
            display = new ArmorStand(level, flag.getX() + 0.5, flag.getY() + 0.15, flag.getZ() + 0.5);
            display.getPersistentData().putBoolean("bannerclaim_siege_display", true);
            display.setInvisible(true);
            display.setNoGravity(true);
            display.setInvulnerable(true);
            display.setSilent(true);
            display.setCustomNameVisible(true);
            if (level.addFreshEntity(display)) breach.displayId = display.getUUID();
        }
        String status;
        ChatFormatting color;
        Claim displayClaim = findClaimByCore(data(level), breach.dimension, breach.claimX, breach.claimY, breach.claimZ);
        boolean reclaimEligible = breach.resolved && breach.mapPathVisible && displayClaim != null
                && isInnermostBreach(data(level), displayClaim, breach);
        // Keep every fully breached chunk green, but tell defenders whether it can be
        // reclaimed now or must wait for a closer breach. Equal-distance breaches are
        // all eligible (handled by isInnermostBreach).
        if (breach.resolved && breach.mapPathVisible && breach.progress >= 100) {
            status = reclaimEligible ? "BREACHED • RECLAIMABLE" : "BREACHED";
            color = ChatFormatting.GREEN;
        } else if (attackers == 0 && defenders == 0) {
            // No forces means a neutral grey flag, including a breached flag being
            // reclaimed and one whose meter has already reached zero.
            status = "NO FORCES";
            color = ChatFormatting.GRAY;
        } else if (breach.resolved && breach.mapPathVisible && !reclaimEligible) {
            status = "BREACHED";
            color = ChatFormatting.DARK_GRAY;
        } else if (attackers > defenders) {
            // Only say attackers are advancing when they are actually raising the meter.
            status = "ATTACKERS ADVANCING";
            color = ChatFormatting.RED;
        } else if (defenders > attackers && breach.resolved && breach.progress > 0) {
            // Only say defenders are reclaiming when they are actually lowering a secured breach.
            status = "DEFENDERS RECLAIMING";
            color = ChatFormatting.BLUE;
        } else if (defenders > attackers && breach.progress <= 0) {
            status = "DEFENDERS CAN BREAK FLAG";
            color = ChatFormatting.AQUA;
        } else if (defenders > attackers) {
            status = "DEFENDERS PUSHING BACK";
            color = ChatFormatting.BLUE;
        } else {
            status = "FLAG CONTESTED";
            color = ChatFormatting.GOLD;
        }
        int filled = Math.max(0, Math.min(10, breach.progress * 10 / (displayClaim != null ? siegeThreshold(displayClaim) : 100)));
        String bar = "█".repeat(filled) + "░".repeat(10 - filled);
        Component label = Component.literal(status + " — " + breach.progress + "% " + bar).withStyle(color);
        display.setCustomName(label);
    }

    private static boolean isSiegeDisplayStand(ArmorStand stand) {
        if (stand.getPersistentData().getBoolean("bannerclaim_siege_display")) return true;
        // Identify legacy progress labels created by older Realmforge builds.
        // Restrict to invisible, invulnerable stands with the distinctive meter.
        Component name = stand.getCustomName();
        if (!stand.isInvisible() || !stand.isInvulnerable() || name == null) return false;
        String label = name.getString();
        return label.contains("%") && label.contains("█") && label.contains("░")
                && (label.contains("ATTACKERS") || label.contains("DEFENDERS")
                    || label.contains("BREACHED") || label.contains("NO FORCES")
                    || label.contains("FLAG CONTESTED"));
    }

    private static void cleanupOrphanSiegeDisplays(ClaimData data, ServerLevel level) {
        String dim = level.dimension().location().toString();
        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof ArmorStand stand) || !isSiegeDisplayStand(stand)) continue;
            boolean valid = false;
            for (Breach breach : data.breaches) {
                if (!breach.dimension.equals(dim)) continue;
                BlockPos flag = new BlockPos(breach.flagX, breach.flagY, breach.flagZ);
                if (stand.distanceToSqr(flag.getX() + 0.5, flag.getY() + 0.15, flag.getZ() + 0.5) > 1.0) continue;
                if (!level.hasChunkAt(flag) || !isRedBanner(level.getBlockState(flag))) continue;
                if (breach.displayId != null && !breach.displayId.equals(stand.getUUID())) continue;
                valid = true;
                break;
            }
            if (!valid) stand.discard();
        }
    }

    private static void removeSiegeDisplay(ServerLevel level, Breach breach) {
        if (breach.displayId != null) {
            Entity entity = level.getEntity(breach.displayId);
            if (entity != null) entity.discard();
        }
        // The display UUID may have been lost or changed during a restart.
        // Clean up only Realmforge displays near this flag, never arbitrary stands.
        BlockPos flag = new BlockPos(breach.flagX, breach.flagY, breach.flagZ);
        if (level.hasChunkAt(flag)) {
            for (ArmorStand stand : level.getEntitiesOfClass(ArmorStand.class,
                    new AABB(flag).inflate(1.0), ClaimEvents::isSiegeDisplayStand)) {
                stand.discard();
            }
        }
        breach.displayId = null;
    }

    private static void renderNearbyClaimBorders(ClaimData data, ServerLevel level, ServerPlayer player) {
        int px = player.blockPosition().getX();
        int pz = player.blockPosition().getZ();
        double py = player.getY() + 0.15;
        String dim = level.dimension().location().toString();
        for (Claim c : data.claims) {
            if (!c.dimension.equals(dim)) continue;
            int minX = (c.sizeChunks > 0 ? minChunkX(c) * 16 : c.x - LEGACY_RADIUS) - 1;
            int maxX = (c.sizeChunks > 0 ? (maxChunkX(c) + 1) * 16 - 1 : c.x + LEGACY_RADIUS) + 1;
            int minZ = (c.sizeChunks > 0 ? minChunkZ(c) * 16 : c.z - LEGACY_RADIUS) - 1;
            int maxZ = (c.sizeChunks > 0 ? (maxChunkZ(c) + 1) * 16 - 1 : c.z + LEGACY_RADIUS) + 1;
            boolean nearWest = Math.abs(px - minX) <= BORDER_VISIBILITY_DISTANCE && pz >= minZ - BORDER_VISIBILITY_DISTANCE && pz <= maxZ + BORDER_VISIBILITY_DISTANCE;
            boolean nearEast = Math.abs(px - maxX) <= BORDER_VISIBILITY_DISTANCE && pz >= minZ - BORDER_VISIBILITY_DISTANCE && pz <= maxZ + BORDER_VISIBILITY_DISTANCE;
            boolean nearNorth = Math.abs(pz - minZ) <= BORDER_VISIBILITY_DISTANCE && px >= minX - BORDER_VISIBILITY_DISTANCE && px <= maxX + BORDER_VISIBILITY_DISTANCE;
            boolean nearSouth = Math.abs(pz - maxZ) <= BORDER_VISIBILITY_DISTANCE && px >= minX - BORDER_VISIBILITY_DISTANCE && px <= maxX + BORDER_VISIBILITY_DISTANCE;
            if (!(nearWest || nearEast || nearNorth || nearSouth)) continue;
            var particle = c.adminPoi ? (c.liege != null ? ParticleTypes.WAX_ON : ParticleTypes.END_ROD) : (c.owner.equals(player.getUUID()) ? ParticleTypes.HAPPY_VILLAGER : (c.liege != null ? ParticleTypes.ENCHANT : ParticleTypes.FLAME));
            if (nearWest || nearEast) {
                int edgeX = nearWest ? minX : maxX;
                int start = Math.max(minZ, pz - BORDER_VISIBILITY_DISTANCE);
                int end = Math.min(maxZ, pz + BORDER_VISIBILITY_DISTANCE);
                for (int z = start; z <= end; z += 2) level.sendParticles(player, particle, false, edgeX + 0.5, py, z + 0.5, 1, 0, 0, 0, 0);
            }
            if (nearNorth || nearSouth) {
                int edgeZ = nearNorth ? minZ : maxZ;
                int start = Math.max(minX, px - BORDER_VISIBILITY_DISTANCE);
                int end = Math.min(maxX, px + BORDER_VISIBILITY_DISTANCE);
                for (int x = start; x <= end; x += 2) level.sendParticles(player, particle, false, x + 0.5, py, edgeZ + 0.5, 1, 0, 0, 0, 0);
            }
        }

        // Highlight every chunk containing a red siege banner so attackers can see
        // which chunk has already been breached and where an adjacent flag can go next.
        DustParticleOptions siegeEdge = new DustParticleOptions(new Vector3f(1.0F, 0.12F, 0.08F), 1.0F);
        for (Breach breach : data.breaches) {
            if (!breach.dimension.equals(dim)) continue;
            BlockPos flagPos = new BlockPos(breach.flagX, breach.flagY, breach.flagZ);
            if (!level.hasChunkAt(flagPos) || !isRedBanner(level.getBlockState(flagPos))) continue;
            int minX = breach.chunkX << 4;
            int maxX = minX + 16;
            int minZ = breach.chunkZ << 4;
            int maxZ = minZ + 16;
            boolean nearWest = Math.abs(px - minX) <= BORDER_VISIBILITY_DISTANCE && pz >= minZ - BORDER_VISIBILITY_DISTANCE && pz <= maxZ + BORDER_VISIBILITY_DISTANCE;
            boolean nearEast = Math.abs(px - maxX) <= BORDER_VISIBILITY_DISTANCE && pz >= minZ - BORDER_VISIBILITY_DISTANCE && pz <= maxZ + BORDER_VISIBILITY_DISTANCE;
            boolean nearNorth = Math.abs(pz - minZ) <= BORDER_VISIBILITY_DISTANCE && px >= minX - BORDER_VISIBILITY_DISTANCE && px <= maxX + BORDER_VISIBILITY_DISTANCE;
            boolean nearSouth = Math.abs(pz - maxZ) <= BORDER_VISIBILITY_DISTANCE && px >= minX - BORDER_VISIBILITY_DISTANCE && px <= maxX + BORDER_VISIBILITY_DISTANCE;
            if (nearWest || nearEast) {
                int edgeX = nearWest ? minX : maxX;
                int start = Math.max(minZ, pz - BORDER_VISIBILITY_DISTANCE);
                int end = Math.min(maxZ, pz + BORDER_VISIBILITY_DISTANCE);
                for (int z = start; z <= end; z += 2) level.sendParticles(player, siegeEdge, false, edgeX + 0.05, py, z + 0.5, 1, 0, 0, 0, 0);
            }
            if (nearNorth || nearSouth) {
                int edgeZ = nearNorth ? minZ : maxZ;
                int start = Math.max(minX, px - BORDER_VISIBILITY_DISTANCE);
                int end = Math.min(maxX, px + BORDER_VISIBILITY_DISTANCE);
                for (int x = start; x <= end; x += 2) level.sendParticles(player, siegeEdge, false, x + 0.5, py, edgeZ + 0.05, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Corner-to-core chain: 3x3 -> three flags, 5x5 -> five flags.
     * These are real red banners and the regular breach control meter manages them.
     * No chunk is force-loaded to display a siege. */
    private static int[] npcSiegeChunk(Claim claim,int stage){
        return NpcSiegeStages.chunk(claim.sizeChunks,claim.x>>4,claim.z>>4,stage);
    }
    static int[] npcSiegeFlagForHolding(MinecraftServer server,NpcKingdomManager.Territory t){
        if(t.npcSiegeAttacker.isEmpty())return null;
        ResourceLocation key=ResourceLocation.tryParse(t.dimension);
        ServerLevel level=key==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,key));
        if(level==null)return null;
        Claim claim=findClaimByCore(data(level),t.dimension,t.x,t.y,t.z);
        if(claim==null)return null;
        int[] chunk=npcSiegeChunk(claim,NpcSiegeStages.stage(t.sizeChunks,t.npcSiegeProgress));
        return new int[]{(chunk[0]<<4)+8,(chunk[1]<<4)+8};
    }
    static int[] npcSiegeFlagForCompany(MinecraftServer server,String attacker,String dimension,int x,int z){
        for(NpcKingdomManager.Kingdom defender:NpcKingdomManager.state(server).kingdoms.values())
            for(NpcKingdomManager.Territory t:defender.territories)
                if(t.dimension.equals(dimension)&&t.npcSiegeAttacker.equals(attacker)
                    &&(long)(t.x-x)*(t.x-x)+(long)(t.z-z)*(t.z-z)<=128L*128L){
                    return npcSiegeFlagForHolding(server,t);
                }
        return null;
    }
    private static String npcKingdomFromOwner(MinecraftServer server,UUID owner){
        for(NpcKingdomManager.Kingdom k:NpcKingdomManager.state(server).kingdoms.values())
            if(npcOwnerId(k.name).equals(owner))return k.name;
        return "";
    }
    private static void npcFlagReclaimed(MinecraftServer server,Breach b,Claim claim){
        if(!b.npcSiege||claim==null)return;
        int stage=npcStageIndex(claim,b.chunkX,b.chunkZ);
        String attacker=npcKingdomFromOwner(server,b.attacker);
        for(NpcKingdomManager.Kingdom defender:NpcKingdomManager.state(server).kingdoms.values())
            for(NpcKingdomManager.Territory holding:defender.territories)
                if(holding.dimension.equals(claim.dimension)&&holding.x==claim.x&&holding.z==claim.z
                    &&holding.npcSiegeAttacker.equals(attacker)){
                    // Reopen the preceding stage. A broken active flag no longer
                    // reappears at its old saved capture percentage.
                    NpcKingdomManager.npcSiegeStage(server,holding,attacker,
                        Math.min(holding.npcSiegeProgress,Math.max(0,stage*100-1)));
                    return;
                }
    }
    private static int npcStageIndex(Claim c,int x,int z){
        for(int i=0;i<Math.max(1,c.sizeChunks);i++){
            int[] p=npcSiegeChunk(c,i);
            if(p[0]==x&&p[1]==z)return i;
        }
        return 0;
    }
    private static void syncNpcFlagProgress(MinecraftServer server,Breach b,Claim c){
        if(!b.npcSiege||c==null)return;
        int stage=npcStageIndex(c,b.chunkX,b.chunkZ);
        String attacker=npcKingdomFromOwner(server,b.attacker);
        for(NpcKingdomManager.Kingdom k:NpcKingdomManager.state(server).kingdoms.values())
            for(NpcKingdomManager.Territory t:k.territories)if(t.dimension.equals(c.dimension)
                &&t.x==c.x&&t.z==c.z)
                NpcKingdomManager.npcSiegeStage(server,t,attacker,stage*100+Math.min(100,
                    NpcSiegeStages.virtualMeter(b.progress,c.fortifications)));
    }
    private static boolean npcBreachFor(Breach b,Claim c){
        return b.npcSiege&&b.dimension.equals(c.dimension)
            &&b.claimX==c.x&&b.claimY==c.y&&b.claimZ==c.z;
    }
    /** Project virtual siege state into the normal, saved player-siege Breach objects.
     * Called only when a physical battlezone has deployed participating companies. */
    static void reconcileNpcSiege(MinecraftServer server,NpcKingdomManager.Territory holding,boolean physical){
        if(!physical||holding.npcSiegeAttacker.isEmpty())return;
        ResourceLocation dimension=ResourceLocation.tryParse(holding.dimension);
        if(dimension==null)return;
        ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,dimension));
        if(level==null)return;
        ClaimData data=data(level);
        Claim claim=findClaimByCore(data,holding.dimension,holding.x,holding.y,holding.z);
        if(claim==null)return;
        // NPC sieges never overwrite or hijack a player's independent raid.
        for(Breach b:data.breaches)if(!b.npcSiege&&b.dimension.equals(claim.dimension)
            &&b.claimX==claim.x&&b.claimY==claim.y&&b.claimZ==claim.z)return;
        int maxStage=Math.max(1,holding.sizeChunks);
        int progress=Math.min(maxStage*100,Math.max(0,holding.npcSiegeProgress));
        int current=Math.min(maxStage-1,progress/100);
        java.util.Set<String> expected=new java.util.HashSet<>();
        for(int stage=0;stage<=current;stage++){
            int[] xy=npcSiegeChunk(claim,stage);
            BlockPos center=new BlockPos((xy[0]<<4)+8,0,(xy[1]<<4)+8);
            if(!level.hasChunkAt(center))return; // No partially materialized flag chain.
            expected.add(xy[0]+":"+xy[1]);
        }
        // Discard old NPC projections if the virtual battlefield shifted its stage.
        for(java.util.Iterator<Breach> it=data.breaches.iterator();it.hasNext();){
            Breach b=it.next();if(!npcBreachFor(b,claim))continue;
            String id=b.chunkX+":"+b.chunkZ;
            int stageIndex=-1;
            for(int i=0;i<=current;i++){
                int[] ch=npcSiegeChunk(claim,i);
                if(ch[0]==b.chunkX&&ch[1]==b.chunkZ){stageIndex=i;break;}
            }
            if(!expected.contains(id)|| (stageIndex>=0&&b.resolved!=(stageIndex<current))){
                BlockPos pos=new BlockPos(b.flagX,b.flagY,b.flagZ);
                if(!level.hasChunkAt(pos))continue; // Keep cleanup record until loaded.
                if(isRedBanner(level.getBlockState(pos)))
                    level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
                removeSiegeDisplay(level,b);
                it.remove();data.setDirty();
            }
        }
        UUID owner=npcOwnerId(holding.npcSiegeAttacker);
        for(int stage=0;stage<=current;stage++){
            int[] chunk=npcSiegeChunk(claim,stage);
            Breach existing=null;
            for(Breach b:data.breaches)if(npcBreachFor(b,claim)&&b.chunkX==chunk[0]&&b.chunkZ==chunk[1]){
                existing=b;break;
            }
            if(existing!=null)continue; // Preserve physical meter and its display.
            int px=(chunk[0]<<4)+8,pz=(chunk[1]<<4)+8;
            int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,px,pz);
            BlockPos pos=new BlockPos(px,y,pz);
            if(!level.hasChunkAt(pos)||!level.getBlockState(pos).isAir())continue;
            level.setBlock(pos,Blocks.RED_BANNER.defaultBlockState(),3);
            Breach breach=new Breach(claim.dimension,claim.x,claim.y,claim.z,chunk[0],chunk[1],px,y,pz,
                level.getGameTime(),owner);
            breach.npcSiege=true;breach.mode="RAID";
            breach.resolved=stage<current;breach.mapPathVisible=breach.resolved;
            breach.progress=NpcSiegeStages.physicalMeter(stage<current?100:progress%100,claim.fortifications);
            data.breaches.add(breach);data.setDirty();
        }
    }
    private static Claim findClaimByCore(ClaimData data, String dimension, int x, int y, int z) {
        for (Claim c : data.claims) if (c.dimension.equals(dimension) && c.x == x && c.y == y && c.z == z) return c;
        return null;
    }

    private static void playerMessage(MinecraftServer server, UUID playerId, String message) {
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player != null) player.displayClientMessage(Component.literal(message), false);
    }

    private static void broadcastServer(MinecraftServer server, String message) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(message), false);
    }

    /** Broadcasts a concise war report with its event label highlighted in yellow. */
    private static void broadcastAnnouncement(MinecraftServer server, String yellowHeading, String message) {
        Component announcement = Component.literal(yellowHeading).withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(message));
        server.getPlayerList().broadcastSystemMessage(announcement, false);
    }

    private static String npcHoldingDisplayName(MinecraftServer server, Claim claim){
        if(server!=null)for(NpcKingdomManager.Kingdom kingdom:NpcKingdomManager.state(server).kingdoms.values()){
            if(!claim.owner.equals(npcOwnerId(kingdom.name)))continue;
            String local=claim.name;
            // Older holdings retained their former kingdom's prefix after conquest.
            // Strip any known NPC kingdom prefix, then derive the label from the CURRENT owner.
            for(NpcKingdomManager.Kingdom known:NpcKingdomManager.state(server).kingdoms.values()){
                String prefix=known.name+" ";
                if(local.regionMatches(true,0,prefix,0,prefix.length())){
                    local=local.substring(prefix.length());
                    break;
                }
            }
            if(local.matches("(?i)outpost[0-9]+"))local="Outpost";
            return kingdom.name+" "+local;
        }
        return claim.name;
    }

    private static String claimOwnerName(MinecraftServer server, UUID owner){
        if(server!=null)for(NpcKingdomManager.Kingdom kingdom:NpcKingdomManager.state(server).kingdoms.values())
            if(owner.equals(npcOwnerId(kingdom.name)))return kingdom.name;
        return playerName(server,owner);
    }

    private static String playerName(MinecraftServer server, UUID playerId) {
        ServerPlayer online = server.getPlayerList().getPlayer(playerId);
        if (online != null) return online.getGameProfile().getName();
        return server.getProfileCache().get(playerId).map(profile -> profile.getName()).orElse("Unknown player");
    }

    private static final class ClaimData extends SavedData {
        final List<Claim> claims = new ArrayList<>();
        final List<Breach> breaches = new ArrayList<>();
        final Map<String,IntrigueEffect> embargoes = new HashMap<>();
        final Map<String,IntrigueEffect> sabotages = new HashMap<>();
        final Map<String,IntrigueEffect> intelligence = new HashMap<>(), bribes = new HashMap<>(), unrest = new HashMap<>(), contamination = new HashMap<>();
        final java.util.Map<UUID, Long> siegeAttackerCooldowns = new java.util.HashMap<>();
        final java.util.Map<UUID, PendingNpcConquest> pendingNpcConquests = new java.util.HashMap<>();
        ClaimData() {}
        static ClaimData load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            ClaimData data = new ClaimData();
            ListTag attackerCooldowns = tag.getList("siegeAttackerCooldowns", Tag.TAG_COMPOUND);
            for (int i = 0; i < attackerCooldowns.size(); i++) {
                CompoundTag cooldownTag = attackerCooldowns.getCompound(i);
                if (cooldownTag.hasUUID("player")) data.siegeAttackerCooldowns.put(cooldownTag.getUUID("player"), cooldownTag.getLong("until"));
            }
            for(Tag entry:tag.getList("pendingNpcConquests",Tag.TAG_COMPOUND)){
                CompoundTag p=(CompoundTag)entry;
                if(!p.hasUUID("winner")||!p.hasUUID("defenderOwner"))continue;
                UUID winner=p.getUUID("winner");
                data.pendingNpcConquests.put(winner,new PendingNpcConquest(
                    winner,p.getString("dimension"),p.getInt("x"),p.getInt("y"),
                    p.getInt("z"),p.getUUID("defenderOwner"),p.getLong("wonAtMillis")));
            }
            for (String kind : new String[]{"embargoes","sabotages","intelligence","bribes","unrest","contamination"}) {
                Map<String,IntrigueEffect> dest = switch(kind) {case "embargoes" -> data.embargoes; case "sabotages" -> data.sabotages; case "intelligence" -> data.intelligence; case "bribes" -> data.bribes; case "unrest" -> data.unrest; default -> data.contamination;};
                ListTag entries = tag.getList(kind,Tag.TAG_COMPOUND);
                for (int i=0;i<entries.size();i++) {
                    CompoundTag t = entries.getCompound(i);
                    if (t.hasUUID("actor")) dest.put(t.getString("key"),new IntrigueEffect(t.getUUID("actor"),t.getLong("start"),t.getLong("until"),kind));
                }
            }
            ListTag claims = tag.getList("claims", Tag.TAG_COMPOUND);
            for (int i = 0; i < claims.size(); i++) {
                CompoundTag t = claims.getCompound(i);
                try {
                    Claim c = new Claim(t.getUUID("owner"), t.getString("dimension"), t.getInt("x"), t.getInt("y"), t.getInt("z"), t.contains("name") ? t.getString("name") : "Unnamed Claim");
                    c.sizeChunks = t.contains("sizeChunks") ? t.getInt("sizeChunks") : 0;
                    if (t.hasUUID("liege")) c.liege = t.getUUID("liege");
                    c.balance = t.getLong("balance"); c.lastIncomeMillis = t.getLong("lastIncomeMillis");
                    c.adminPoi = t.getBoolean("adminPoi"); c.garrison = t.getBoolean("garrison"); c.garrisonConfigured = t.getBoolean("garrisonConfigured"); c.fortifications = t.getBoolean("fortifications"); c.administration = t.getBoolean("administration"); c.bulwark = t.getBoolean("bulwark"); for (Tag up : t.getList("extraUpgrades", Tag.TAG_STRING)) c.extraUpgrades.add(up.getAsString());
                    ListTag scrolls = t.getList("garrisonScrolls", Tag.TAG_COMPOUND);
                    for (int j=0;j<Math.min(5,scrolls.size());j++) {
                        CompoundTag entry = scrolls.getCompound(j);
                        int slot = entry.getInt("slot");
                        if (slot >= 0 && slot < 5) c.garrisonScrolls.set(slot, ItemStack.parseOptional(registries, entry.getCompound("stack")));
                    }
                    if (t.contains("resourceOutputs", Tag.TAG_LIST)) {
                        ListTag outputs = t.getList("resourceOutputs", Tag.TAG_COMPOUND);
                        for (int j = 0; j < outputs.size(); j++) {
                            CompoundTag output = outputs.getCompound(j);
                            String item = output.getString("item");
                            int amount = Math.max(1, output.getInt("amount"));
                            if (!item.isBlank() && resolveItem(item) != Items.AIR) c.resourceOutputs.put(item, amount);
                        }
                    }
                    if (t.contains("resourceBalances", Tag.TAG_LIST)) {
                        ListTag balances = t.getList("resourceBalances", Tag.TAG_COMPOUND);
                        for (int j = 0; j < balances.size(); j++) {
                            CompoundTag balance = balances.getCompound(j);
                            String item = balance.getString("item");
                            if (!item.isBlank()) c.resourceBalances.put(item, Math.max(0L, balance.getLong("amount")));
                        }
                    }
                    // Migrate POIs saved by the earlier single-resource implementation.
                    if (c.resourceOutputs.isEmpty() && t.contains("resourceItem")) {
                        String legacyItem = t.getString("resourceItem");
                        int legacyAmount = t.contains("resourceAmountPerCycle") ? Math.max(1, t.getInt("resourceAmountPerCycle")) : 1;
                        c.resourceOutputs.put(legacyItem, legacyAmount);
                        c.resourceBalances.put(legacyItem, Math.max(0L, t.getLong("resourceBalance")));
                    }
                    for (String item : c.resourceOutputs.keySet()) c.resourceBalances.putIfAbsent(item, 0L);
                    c.infrastructure.deserialize(t.getString("infrastructure164"),c.sizeChunks);
                    c.infrastructureGrowth=Math.max(0,t.getInt("infrastructureGrowth"));
                    c.infrastructureGrowthMilli=Math.max(0,Math.min(999,t.getInt("infrastructureGrowthMilli")));
                    c.siegeCooldownUntilMillis = t.contains("siegeCooldownUntilMillis") ? t.getLong("siegeCooldownUntilMillis") : 0L;
                    data.claims.add(c);
                } catch (Exception ignored) {}
            }
            ListTag breaches = tag.getList("breaches", Tag.TAG_COMPOUND);
            for (int i = 0; i < breaches.size(); i++) {
                CompoundTag t = breaches.getCompound(i);
                try {
                    Breach b = new Breach(t.getString("dimension"), t.getInt("claimX"), t.getInt("claimY"), t.getInt("claimZ"), t.getInt("chunkX"), t.getInt("chunkZ"), t.getInt("flagX"), t.getInt("flagY"), t.getInt("flagZ"), t.getLong("startedAt"), t.hasUUID("attacker") ? t.getUUID("attacker") : new UUID(0,0));
                    b.mode = t.contains("mode") ? t.getString("mode") : "RAID"; b.npcSiege=t.getBoolean("npcSiege"); b.resolved = t.getBoolean("resolved"); b.mapPathVisible = t.getBoolean("mapPathVisible"); b.progress = t.contains("progress") ? t.getInt("progress") : 0; b.controlRemainder = t.contains("controlRemainder") ? t.getInt("controlRemainder") : 0; b.controlSide = t.contains("controlSide") ? t.getInt("controlSide") : 0; b.sabotageRemainder = t.getInt("sabotageRemainder"); if (t.hasUUID("displayId")) b.displayId = t.getUUID("displayId");
                    int tx=t.getInt("targetX"), ty=t.getInt("targetY"), tz=t.getInt("targetZ");
                    if (t.contains("hasTarget") && t.getBoolean("hasTarget")) b.targetClaim = findClaimByCore(data, t.getString("targetDimension"), tx, ty, tz);
                    data.breaches.add(b);
                } catch (Exception ignored) {}
            }
            return data;
        }
        @Override public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            for (String kind : new String[]{"embargoes","sabotages","intelligence","bribes","unrest","contamination"}) {
                Map<String,IntrigueEffect> src = switch(kind) {case "embargoes" -> embargoes; case "sabotages" -> sabotages; case "intelligence" -> intelligence; case "bribes" -> bribes; case "unrest" -> unrest; default -> contamination;};
                ListTag entries = new ListTag();
                src.forEach((key,e)->{if(e.until>System.currentTimeMillis()){CompoundTag t=new CompoundTag();t.putString("key",key);t.putUUID("actor",e.actor);t.putLong("until",e.until);t.putLong("start",e.start);entries.add(t);}});
                tag.put(kind,entries);
            }
            ListTag claimsTag = new ListTag();
            for (Claim c : claims) {
                CompoundTag t = new CompoundTag(); t.putUUID("owner", c.owner); t.putString("dimension", c.dimension); t.putInt("x", c.x); t.putInt("y", c.y); t.putInt("z", c.z); t.putString("name", c.name); t.putInt("sizeChunks", c.sizeChunks);
                if (c.liege != null) t.putUUID("liege", c.liege); t.putLong("balance", c.balance); t.putLong("lastIncomeMillis", c.lastIncomeMillis); t.putLong("siegeCooldownUntilMillis", c.siegeCooldownUntilMillis);
                t.putString("infrastructure164",c.infrastructure.serialize());
                t.putInt("infrastructureGrowth",c.infrastructureGrowth);
                t.putInt("infrastructureGrowthMilli",c.infrastructureGrowthMilli);
                t.putBoolean("adminPoi", c.adminPoi); t.putBoolean("garrison", c.garrison); t.putBoolean("garrisonConfigured", c.garrisonConfigured); t.putBoolean("fortifications", c.fortifications); t.putBoolean("administration", c.administration); t.putBoolean("bulwark", c.bulwark); ListTag upgradesTag = new ListTag(); for (String up : c.extraUpgrades) upgradesTag.add(net.minecraft.nbt.StringTag.valueOf(up)); t.put("extraUpgrades", upgradesTag);
                ListTag garrisonScrollTags = new ListTag();
                for (int i=0;i<5;i++) if (!c.garrisonScrolls.get(i).isEmpty()) {
                    CompoundTag entry = new CompoundTag(); entry.putInt("slot",i);
                    entry.put("stack", c.garrisonScrolls.get(i).save(registries));
                    garrisonScrollTags.add(entry);
                }
                t.put("garrisonScrolls", garrisonScrollTags);
                ListTag outputsTag = new ListTag();
                for (var output : c.resourceOutputs.entrySet()) { CompoundTag outputTag = new CompoundTag(); outputTag.putString("item", output.getKey()); outputTag.putInt("amount", output.getValue()); outputsTag.add(outputTag); }
                t.put("resourceOutputs", outputsTag);
                ListTag balancesTag = new ListTag();
                for (var balance : c.resourceBalances.entrySet()) { CompoundTag balanceTag = new CompoundTag(); balanceTag.putString("item", balance.getKey()); balanceTag.putLong("amount", balance.getValue()); balancesTag.add(balanceTag); }
                t.put("resourceBalances", balancesTag); claimsTag.add(t);
            }
            tag.put("claims", claimsTag);
            ListTag pendingConquests=new ListTag();
            for(PendingNpcConquest p:pendingNpcConquests.values()){
                CompoundTag v=new CompoundTag();
                v.putUUID("winner",p.winner());v.putUUID("defenderOwner",p.defenderOwner());
                v.putString("dimension",p.dimension());v.putInt("x",p.x());
                v.putInt("y",p.y());v.putInt("z",p.z());
                v.putLong("wonAtMillis",p.wonAtMillis());
                pendingConquests.add(v);
            }
            tag.put("pendingNpcConquests",pendingConquests);

            ListTag breachesTag = new ListTag();
            for (Breach b : breaches) {
                CompoundTag t = new CompoundTag(); t.putString("dimension", b.dimension); t.putInt("claimX", b.claimX); t.putInt("claimY", b.claimY); t.putInt("claimZ", b.claimZ); t.putInt("chunkX", b.chunkX); t.putInt("chunkZ", b.chunkZ); t.putInt("flagX", b.flagX); t.putInt("flagY", b.flagY); t.putInt("flagZ", b.flagZ); t.putLong("startedAt", b.startedAt); t.putUUID("attacker", b.attacker); t.putString("mode", b.mode); t.putBoolean("resolved", b.resolved); t.putBoolean("npcSiege",b.npcSiege); t.putBoolean("mapPathVisible", b.mapPathVisible); t.putInt("progress", b.progress); t.putInt("controlRemainder", b.controlRemainder); t.putInt("controlSide", b.controlSide); t.putInt("sabotageRemainder", b.sabotageRemainder); if (b.displayId != null) t.putUUID("displayId", b.displayId);
                if (b.targetClaim != null) { t.putBoolean("hasTarget", true); t.putString("targetDimension", b.targetClaim.dimension); t.putInt("targetX", b.targetClaim.x); t.putInt("targetY", b.targetClaim.y); t.putInt("targetZ", b.targetClaim.z); }
                breachesTag.add(t);
            }
            tag.put("breaches", breachesTag);
            ListTag attackerCooldowns = new ListTag();
            for (var entry : siegeAttackerCooldowns.entrySet()) {
                if (entry.getValue() <= System.currentTimeMillis()) continue;
                CompoundTag cooldownTag = new CompoundTag();
                cooldownTag.putUUID("player", entry.getKey());
                cooldownTag.putLong("until", entry.getValue());
                attackerCooldowns.add(cooldownTag);
            }
            tag.put("siegeAttackerCooldowns", attackerCooldowns);
            return tag;
        }
    }
    private static final class Claim {
        UUID owner; final String dimension; final int x,z; int y; String name; UUID liege; long balance; long lastIncomeMillis; long siegeCooldownUntilMillis; int sizeChunks;
        final Set<String> extraUpgrades = new HashSet<>();
        final HoldingInfrastructure.Site infrastructure=new HoldingInfrastructure.Site();
        int infrastructureGrowth=0,infrastructureGrowthMilli=0;
        boolean adminPoi; boolean garrison; boolean garrisonConfigured; boolean fortifications; boolean administration; boolean bulwark;
        final java.util.List<ItemStack> garrisonScrolls = new java.util.ArrayList<>(java.util.Collections.nCopies(5, ItemStack.EMPTY));
        final Map<String, Integer> resourceOutputs = new LinkedHashMap<>();
        final Map<String, Long> resourceBalances = new LinkedHashMap<>();
        Claim(UUID owner, String dimension, int x, int y, int z, String name) { this.owner=owner; this.dimension=dimension; this.x=x; this.y=y; this.z=z; this.name=name; long now=System.currentTimeMillis(); this.lastIncomeMillis=now-Math.floorMod(now, 6L*60L*60L*1000L); }
    }
    private static final class Breach {
        final String dimension; final int claimX,claimY,claimZ,chunkX,chunkZ,flagX,flagY,flagZ; final long startedAt; final UUID attacker; String mode="RAID"; Claim targetClaim; boolean resolved; boolean mapPathVisible; boolean npcSiege=false; int progress = 0; int controlRemainder = 0; int controlSide = 0; int sabotageRemainder = 0; boolean lastStandTriggered; long lastStandUntil; long lastControlTick; UUID displayId;
        Breach(String dimension,int claimX,int claimY,int claimZ,int chunkX,int chunkZ,int flagX,int flagY,int flagZ,long startedAt,UUID attacker) { this.dimension=dimension;this.claimX=claimX;this.claimY=claimY;this.claimZ=claimZ;this.chunkX=chunkX;this.chunkZ=chunkZ;this.flagX=flagX;this.flagY=flagY;this.flagZ=flagZ;this.startedAt=startedAt;this.attacker=attacker; }
    }
    private record PendingClaim(String dimension, BlockPos pos, net.minecraft.core.Direction face, InteractionHand hand, int sizeChunks, long expiresAtGameTick) {}
    private static final class ItemStackLike {
        static void consumeWhiteBanner(ServerPlayer player, InteractionHand hand) {
            net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
            if (!player.getAbilities().instabuild && stack.is(Blocks.WHITE_BANNER.asItem())) stack.shrink(1);
            else if (!player.getAbilities().instabuild && stack.is(Blocks.WHITE_WALL_BANNER.asItem())) stack.shrink(1);
        }
    }
}
