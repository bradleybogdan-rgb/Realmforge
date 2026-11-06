package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ConvoySnapshotPayload(List<Wagon> wagons) implements CustomPacketPayload {
    public static final Type<ConvoySnapshotPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "convoy_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConvoySnapshotPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            buf.writeVarInt(payload.wagons().size());
            for (Wagon w : payload.wagons()) {
                buf.writeUtf(w.name()); buf.writeUtf(w.dimension());
                buf.writeInt(w.x()); buf.writeInt(w.y()); buf.writeInt(w.z()); buf.writeUtf(w.heading()); buf.writeUtf(w.movement());
            }
        },
        buf -> {
            int count = buf.readVarInt();
            if (count < 0 || count > 4096) throw new IllegalArgumentException("Invalid convoy count");
            List<Wagon> wagons = new ArrayList<>();
            for (int i = 0; i < count; i++) wagons.add(new Wagon(buf.readUtf(256), buf.readUtf(256), buf.readInt(), buf.readInt(), buf.readInt(), buf.readUtf(64), buf.readUtf(32)));
            return new ConvoySnapshotPayload(wagons);
        });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public record Wagon(String name, String dimension, int x, int y, int z, String heading, String movement) {}
}
