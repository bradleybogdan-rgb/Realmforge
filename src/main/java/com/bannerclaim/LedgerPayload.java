package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Private, per-viewer ledger data. Never send other kingdoms' balances. */
public record LedgerPayload(List<Entry> entries, long nextCycleMillis) implements CustomPacketPayload {
    public static final Type<LedgerPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "ledger_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LedgerPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            buf.writeVarInt(payload.entries.size());
            for (Entry e : payload.entries) {
                buf.writeUtf(e.name); buf.writeUtf(e.owner); buf.writeUtf(e.liege);
                buf.writeUtf(e.dimension); buf.writeUtf(e.outputs); buf.writeUtf(e.stored);
                buf.writeUtf(e.siege); buf.writeVarInt(e.x); buf.writeVarInt(e.y); buf.writeVarInt(e.z);
                buf.writeVarInt(e.size); buf.writeLong(e.emeralds); buf.writeLong(e.cooldown);
                buf.writeBoolean(e.poi); buf.writeBoolean(e.mine); buf.writeBoolean(e.treasury); buf.writeBoolean(e.travelAllowed); buf.writeBoolean(e.garrison); buf.writeBoolean(e.fortifications); buf.writeBoolean(e.administration); buf.writeBoolean(e.bulwark); buf.writeUtf(e.extraUpgrades); buf.writeUtf(e.infrastructure,1024); buf.writeVarInt(e.growth); buf.writeVarInt(e.capacity);
                buf.writeUtf(e.ownerKingdom); buf.writeVarInt(e.legacyGarrisonStrength); buf.writeBoolean(e.canConfigureLegacyGarrison);
            }
            buf.writeLong(payload.nextCycleMillis);
        },
        buf -> {
            int size = buf.readVarInt();
            if (size < 0 || size > 10000) throw new IllegalArgumentException("Invalid ledger size");
            List<Entry> entries = new ArrayList<>();
            for (int i=0; i<size; i++) entries.add(new Entry(
                buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(4096),
                buf.readUtf(4096), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readLong(), buf.readLong(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readUtf(), buf.readUtf(1024), buf.readVarInt(),buf.readVarInt(),
                buf.readUtf(), buf.readVarInt(), buf.readBoolean()));
            return new LedgerPayload(entries, buf.readLong());
        });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public record Entry(String name, String owner, String liege, String dimension, String outputs,
                        String stored, String siege, int x, int y, int z, int size, long emeralds,
                        long cooldown, boolean poi, boolean mine, boolean treasury, boolean travelAllowed, boolean garrison, boolean fortifications, boolean administration, boolean bulwark, String extraUpgrades,
                        String infrastructure,int growth,int capacity,String ownerKingdom,
                        int legacyGarrisonStrength,boolean canConfigureLegacyGarrison) {}
}
