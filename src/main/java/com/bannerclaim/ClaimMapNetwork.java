package com.bannerclaim;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ClaimMapNetwork {
    private ClaimMapNetwork() { }
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("11");
        registrar.playToClient(HoldSelectionPayload.TYPE,HoldSelectionPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->PatrolMapClick.beginHolding(payload.name(),payload.dimension())));
        registrar.playToServer(RegimentLODInterestPayload.TYPE,RegimentLODInterestPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{
                if(context.player() instanceof ServerPlayer player)RegimentLODInterest.accept(player,payload);
            }));
        registrar.playToServer(RegimentBenchmarkProbePayload.TYPE,RegimentBenchmarkProbePayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{
                if(context.player() instanceof ServerPlayer player)RegimentBenchmarkServer.reply(player,payload);
            }));
        registrar.playToClient(RegimentBenchmarkSamplePayload.TYPE,RegimentBenchmarkSamplePayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->RegimentBenchmarkRunner.receive(payload)));
        registrar.playToClient(RegimentVirtualLODTransfer.TYPE,RegimentVirtualLODTransfer.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->RegimentRenderLOD.receiveVirtual(payload)));
        registrar.playToClient(RegimentDistantRenderPayload.TYPE,RegimentDistantRenderPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->RegimentRenderLOD.receiveDistant(payload)));
        registrar.playToClient(RegimentRenderRosterPayload.TYPE,RegimentRenderRosterPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->RegimentRenderLOD.receiveRoster(payload)));
        registrar.playToClient(RegimentSyncPayload.TYPE,RegimentSyncPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->RegimentLabClient.receive(payload)));
        registrar.playToServer(BattalionOrderPayload.TYPE,BattalionOrderPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{
                if(context.player() instanceof ServerPlayer player)BattalionManager.handle(player,payload);
            }));
        registrar.playToClient(BattalionSnapshotPayload.TYPE,BattalionSnapshotPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->BattalionClientData.receive(payload)));
        registrar.playToServer(RegimentCommandPayload.TYPE,RegimentCommandPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player)RegimentCommandPayload.handle(player,payload);}));
        registrar.playToClient(MobF4SyncPayload.TYPE,MobF4SyncPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->MobF4Client.receive(payload)));
        registrar.playToServer(MobF4OrderPayload.TYPE,MobF4OrderPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player)MobF4OrderPayload.handle(player,payload);}));
        registrar.playToServer(MobF4DragPayload.TYPE,MobF4DragPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player)MobF4DragPayload.handle(player,payload);}));
        registrar.playToServer(MobContractPayload.TYPE,MobContractPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player)MobContractPayload.handle(player,payload);}));
        registrar.playToServer(LocalReputationActionPayload.TYPE,LocalReputationActionPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player)LocalReputationManager.action(player,payload);}));
        registrar.playToClient(LocalReputationPayload.TYPE,LocalReputationPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->LocalReputationScreen.receive(payload)));
        registrar.playToServer(SpyActionPayload.TYPE,SpyActionPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{
                if(context.player() instanceof ServerPlayer player)SpyManager.action(player,payload);
            }));
        registrar.playToClient(SpySnapshotPayload.TYPE,SpySnapshotPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->SpyScreen.receive(payload)));
        registrar.playToClient(ClaimMapSyncPayload.TYPE, ClaimMapSyncPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClaimMapClientData.setSnapshot(payload)));
        registrar.playToClient(ConvoySnapshotPayload.TYPE, ConvoySnapshotPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> LedgerScreen.updateConvoys(payload)));
        registrar.playToServer(PatrolPacket.TYPE, PatrolPacket.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) PatrolManager.action(player, payload);
                }));
        registrar.playToClient(AdminSnapshotPayload.TYPE,AdminSnapshotPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->AdminScreen.receive(payload)));
        registrar.playToServer(AdminActionPayload.TYPE,AdminActionPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{
                if(context.player() instanceof ServerPlayer player)NpcKingdomManager.adminAction(player,payload);
            }));
        registrar.playToClient(BattleReportPayload.TYPE,BattleReportPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->{
                if(net.minecraft.client.Minecraft.getInstance().screen instanceof BattleReportScreen screen)screen.update(payload);
            }));
        registrar.playToClient(PatrolSnapshot.TYPE, PatrolSnapshot.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> PatrolScreen.receive(payload)));
        registrar.playToServer(GarrisonMenuPayload.TYPE, GarrisonMenuPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) ClaimEvents.openGarrisonMenu(player, payload);
                }));
        registrar.playToServer(InfrastructureActionPayload.TYPE,InfrastructureActionPayload.STREAM_CODEC,
                (payload,context)->context.enqueueWork(()->{
                    if(context.player() instanceof ServerPlayer player){
                        try{
                            if("great_work".equals(payload.action()))
                                ClaimEvents.constructGreatWork(player,payload.dimension(),payload.x(),payload.y(),payload.z(),payload.category());
                            else ClaimEvents.changeInfrastructure(player,payload.dimension(),payload.x(),payload.y(),payload.z(),
                                payload.category(),payload.action(),payload.charter());
                            ClaimEvents.sendMapSnapshot(player);
                            PacketDistributor.sendToPlayer(player,ClaimEvents.ledgerSnapshotForWeb(player.serverLevel(),player));
                        }catch(IllegalArgumentException ex){player.sendSystemMessage(Component.literal(ex.getMessage()));}
                    }
                }));
        registrar.playToServer(HoldingUpgradePayload.TYPE, HoldingUpgradePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) ClaimEvents.purchaseGarrison(player, payload);
                }));
        registrar.playToServer(IntrigueActionPayload.TYPE, IntrigueActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) ClaimEvents.performIntrigue(player, payload);
                }));
        registrar.playToServer(ConvoyRequestPayload.TYPE, ConvoyRequestPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) {
                        if (PENDING_SCOUTS.containsKey(player.getUUID())) {
                            player.sendSystemMessage(Component.literal("A convoy intelligence report is already being prepared."));
                        } else if (ClaimEvents.countEmeralds(player) < 100) {
                            player.sendSystemMessage(Component.literal("Convoy scouting requires 100 emeralds."));
                        } else {
                            ClaimEvents.consumeEmeralds(player, 100);
                            startConvoyScout(player);
                            player.sendSystemMessage(Component.literal("Your request has been received. A convoy intelligence report will be delivered to your ledger shortly."));
                        }
                    }
                }));
        registrar.playToClient(LedgerPayload.TYPE, LedgerPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> LedgerScreen.open(payload)));
        registrar.playToClient(TerritoryStatusPayload.TYPE,TerritoryStatusPayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->TerritoryMapCard.receive(payload)));
        registrar.playToClient(VillagerDialoguePayload.TYPE,VillagerDialoguePayload.STREAM_CODEC,
            (payload,context)->context.enqueueWork(()->VillagerDialogueScreen.receive(payload)));
        registrar.playToClient(ChronicleSnapshotPayload.TYPE, ChronicleSnapshotPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ChronicleScreen.open(payload)));
        registrar.playToServer(ChronicleRequestPayload.TYPE, ChronicleRequestPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) WorldChronicle.openJournal(player);
                }));
        registrar.playToClient(DiplomacySnapshotPayload.TYPE, DiplomacySnapshotPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> DiplomacyScreen.update(payload)));
        registrar.playToServer(HeraldryStudioSavePayload.TYPE, HeraldryStudioSavePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player)
                        DiplomacyManager.saveHeraldryStudio(player, payload.recipe());
                }));
        registrar.playToServer(DiplomacyActionPayload.TYPE, DiplomacyActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) DiplomacyManager.act(player, payload);
                }));
        registrar.playToServer(LedgerTravelPayload.TYPE, LedgerTravelPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) ClaimEvents.travelFromLedger(player, payload);
                }));
        registrar.playToServer(LedgerCollectPayload.TYPE, LedgerCollectPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) ClaimEvents.collectLedgerFromGui(player, payload);
                }));
    }
    // Snapshot entity positions at purchase time, then compare after 200 server ticks.
    // A request is per-player, and the server never scans convoys every tick.
    private record Position(String dimension, double x, double z) { }
    private record PendingScout(long dueTick, Map<UUID, Position> positions) { }
    private static final Map<UUID, PendingScout> PENDING_SCOUTS = new HashMap<>();
    static void clearSession() { PENDING_SCOUTS.clear(); }
    private static final ResourceLocation COACH_TYPE = ResourceLocation.fromNamespaceAndPath("caravansconvoys", "wagon_coach");

    private static boolean isCoach(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).equals(COACH_TYPE);
    }

    private static void startConvoyScout(ServerPlayer player) {
        Map<UUID, Position> initial = new HashMap<>();
        for (ServerLevel level : player.server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (isCoach(entity)) initial.put(entity.getUUID(),
                    new Position(level.dimension().location().toString(), entity.getX(), entity.getZ()));
            }
        }
        long due = player.server.overworld().getGameTime() + 200L;
        PENDING_SCOUTS.put(player.getUUID(), new PendingScout(due, initial));
    }

    @SubscribeEvent
    public static void onScoutTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        long now = server.overworld().getGameTime();
        var iterator = PENDING_SCOUTS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (now < entry.getValue().dueTick()) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) sendConvoys(player, entry.getValue().positions());
            iterator.remove();
        }
    }

    private static void sendConvoys(ServerPlayer player, Map<UUID, Position> initial) {
        List<ConvoySnapshotPayload.Wagon> wagons = new ArrayList<>();
        for (ServerLevel level : player.server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (!isCoach(entity)) continue;
                if (wagons.size() >= 4096) break;
                String dimension = level.dimension().location().toString();
                Position previous = initial.get(entity.getUUID());
                String movement = "Unknown";
                if (previous != null && previous.dimension().equals(dimension)) {
                    double dx = entity.getX() - previous.x();
                    double dz = entity.getZ() - previous.z();
                    // More than a quarter block over the scouting interval counts as movement.
                    movement = dx * dx + dz * dz > 0.0625 ? "Moving" : "Stationary";
                }
                wagons.add(new ConvoySnapshotPayload.Wagon(entity.getName().getString(),
                    dimension, entity.getBlockX(), entity.getBlockY(), entity.getBlockZ(),
                    convoyHeading(entity), movement));
            }
        }
        PacketDistributor.sendToPlayer(player, new ConvoySnapshotPayload(wagons));
        player.sendSystemMessage(Component.literal("A fresh convoy intelligence report has arrived in your ledger."));
    }

    private static String convoyHeading(Entity entity) {
        // Minecraft yaw: 0 = south, 90 = west, 180 = north, 270 = east.
        double degrees = (entity.getYRot() + 180.0) % 360.0;
        if (degrees < 0) degrees += 360.0;
        String[] directions = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        int index = ((int) Math.floor((degrees + 22.5) / 45.0)) % 8;
        return directions[index] + " (" + Math.round(degrees) + "\u00b0)";
    }

    public static void sendLedger(ServerPlayer player, LedgerPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
    public static void sendSnapshot(ServerPlayer player, ClaimMapSyncPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
