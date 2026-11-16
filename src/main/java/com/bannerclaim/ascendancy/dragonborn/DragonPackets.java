package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DragonPackets {
    enum Menu { CUSTOMIZE, TRAIN, REFRESH_TRAINING }

    record OpenMenu(int entity, java.util.UUID dragon, Menu menu, int points, CompoundTag ranks) implements CustomPacketPayload {
        static final Type<OpenMenu> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bannerclaim","dragon_menu"));
        static final StreamCodec<RegistryFriendlyByteBuf,OpenMenu> CODEC = StreamCodec.of(
                (buf,value) -> {
                    buf.writeVarInt(value.entity); buf.writeUUID(value.dragon); buf.writeEnum(value.menu);
                    buf.writeVarInt(value.points); buf.writeNbt(value.ranks);
                },
                buf -> new OpenMenu(buf.readVarInt(),buf.readUUID(),buf.readEnum(Menu.class),buf.readVarInt(),
                        readCompound(buf)));
        @Override public Type<OpenMenu> type() { return TYPE; }
    }

    record SaveAppearance(int entity, java.util.UUID dragon, String body, CompoundTag skin) implements CustomPacketPayload {
        static final Type<SaveAppearance> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bannerclaim","dragon_save_skin"));
        static final StreamCodec<RegistryFriendlyByteBuf,SaveAppearance> CODEC = StreamCodec.of(
                (buf,value) -> { buf.writeVarInt(value.entity); buf.writeUUID(value.dragon); buf.writeUtf(value.body,256); buf.writeNbt(value.skin); },
                buf -> new SaveAppearance(buf.readVarInt(),buf.readUUID(),buf.readUtf(256),readCompound(buf)));
        @Override public Type<SaveAppearance> type() { return TYPE; }
    }

    public record TrainingRank(int entity, java.util.UUID dragon, String ability, boolean increase) implements CustomPacketPayload {
        static final Type<TrainingRank> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bannerclaim","dragon_training_rank"));
        static final StreamCodec<RegistryFriendlyByteBuf,TrainingRank> CODEC = StreamCodec.of(
                (buf,value) -> {
                    buf.writeVarInt(value.entity); buf.writeUUID(value.dragon); buf.writeUtf(value.ability,256); buf.writeBoolean(value.increase);
                },
                buf -> new TrainingRank(buf.readVarInt(),buf.readUUID(),buf.readUtf(256),buf.readBoolean()));
        @Override public Type<TrainingRank> type() { return TYPE; }
    }
    enum CompanionAction {
        MOUNT("Mount","","off"), FOLLOW("Follow","follow","off"), STAY("Stay","hold","off"),
        HUNT_ENEMIES("Hunt enemies","hunt","enemies"), HUNT_NEUTRAL("Hunt neutral","hunt","neutral"),
        HUNT_BOTH("Hunt both","hunt","both"), FLY("Fly","fly","off"), LAND("Land","land","off");

        final String label, command, hunt;
        CompanionAction(String label, String command, String hunt) {
            this.label=label;
            this.command=command;
            this.hunt=hunt;
        }
    }

    record Order(int entity, CompanionAction action) implements CustomPacketPayload {
        static final Type<Order> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bannerclaim","dragon_order"));
        static final StreamCodec<RegistryFriendlyByteBuf,Order> CODEC = StreamCodec.of(
                (buf, value) -> { buf.writeVarInt(value.entity); buf.writeEnum(value.action); },
                buf -> new Order(buf.readVarInt(),buf.readEnum(CompanionAction.class)));
        @Override public Type<Order> type() { return TYPE; }
    }
    public record Visual(int entity, int form, int gesture) implements CustomPacketPayload {
        static final Type<Visual> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bannerclaim", "dragon_visual"));
        static final StreamCodec<RegistryFriendlyByteBuf, Visual> CODEC = StreamCodec.of(
                (buf, v) -> { buf.writeVarInt(v.entity); buf.writeByte(v.form); buf.writeByte(v.gesture); },
                buf -> new Visual(buf.readVarInt(), buf.readByte(), buf.readByte()));
        @Override public Type<Visual> type() { return TYPE; }
    }

    public record Ride(byte forward, byte sideways, boolean sprint, boolean jump) implements CustomPacketPayload {
        static final Type<Ride> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bannerclaim", "dragon_ride"));
        static final StreamCodec<RegistryFriendlyByteBuf, Ride> CODEC = StreamCodec.of(
                (buf, v) -> { buf.writeByte(v.forward); buf.writeByte(v.sideways); buf.writeBoolean(v.sprint); buf.writeBoolean(v.jump); },
                buf -> new Ride(buf.readByte(), buf.readByte(), buf.readBoolean(), buf.readBoolean()));
        @Override public Type<Ride> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(OpenMenu.TYPE,OpenMenu.CODEC,(payload,context) ->
                context.enqueueWork(() -> DragonVisuals.openCompanionMenu(payload)));
        registrar.playToServer(SaveAppearance.TYPE,SaveAppearance.CODEC,(payload,context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) Dragonborn.saveAppearance(player,payload);
        }));
        registrar.playToServer(TrainingRank.TYPE,TrainingRank.CODEC,(payload,context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) Dragonborn.trainCompanion(player,payload);
        }));
        registrar.playToServer(Order.TYPE,Order.CODEC,(payload,context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) Dragonborn.companionOrder(player,payload.entity,payload.action);
        }));
        registrar.playToClient(Visual.TYPE, Visual.CODEC, (payload, context) ->
                context.enqueueWork(() -> DragonVisuals.receive(payload)));
        registrar.playToServer(Ride.TYPE, Ride.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer p) {
                if (p.getVehicle() instanceof DragonCompanion mount)
                    mount.input(p, Math.clamp(payload.forward, -1, 1), Math.clamp(payload.sideways, -1, 1), payload.sprint);
                else Dragonborn.wingInput(p, payload.jump);
            }
        }));
    }

    static void open(ServerPlayer player, DragonCompanion dragon, Menu menu, int care) {
        PacketDistributor.sendToPlayer(player,new OpenMenu(dragon.getId(),dragon.getUUID(),menu,
                DragonSurvivalBridge.points(dragon,care),dragon.skillRanks()));
    }

    private static CompoundTag readCompound(RegistryFriendlyByteBuf buf) {
        if(buf.readNbt(NbtAccounter.create(65536)) instanceof CompoundTag tag) return tag;
        throw new io.netty.handler.codec.DecoderException("Expected a compound dragon profile");
    }

    private DragonPackets() {}
}
