package com.bannerclaim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A recent server-tick window. Tick duration is server-thread wall-clock time, not total CPU usage. */
public record RegimentBenchmarkSamplePayload(int requestId, int samples,
        float averageMs, float p95Ms, float maxMs, long tickSequence,
        long aiNanos, long patrolNanos, long kingdomNanos, long rosterNanos) implements CustomPacketPayload {
    public static final Type<RegimentBenchmarkSamplePayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"benchmark_sample"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RegimentBenchmarkSamplePayload> STREAM_CODEC = StreamCodec.of(
        (b,p)->{b.writeVarInt(p.requestId());b.writeVarInt(p.samples());b.writeFloat(p.averageMs());
            b.writeFloat(p.p95Ms());b.writeFloat(p.maxMs());
            b.writeLong(p.tickSequence());b.writeLong(p.aiNanos());b.writeLong(p.patrolNanos());
            b.writeLong(p.kingdomNanos());b.writeLong(p.rosterNanos());},
        b->new RegimentBenchmarkSamplePayload(b.readVarInt(),b.readVarInt(),b.readFloat(),b.readFloat(),b.readFloat(),b.readLong(),b.readLong(),b.readLong(),b.readLong(),b.readLong()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
