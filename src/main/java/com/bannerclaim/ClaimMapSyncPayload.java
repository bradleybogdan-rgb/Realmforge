package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server snapshot used by the client-side Xaero overlay. */
public record ClaimMapSyncPayload(List<MapClaim> claims, List<SiegeChunk> siegeChunks) implements CustomPacketPayload {
    public static final Type<ClaimMapSyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "claim_map_sync"));
    // StreamCodec.composite in this Minecraft version supports at most six fields.
    // Encode the seven-field claim record explicitly to keep the packet compatible.
    private static final StreamCodec<RegistryFriendlyByteBuf, MapClaim> CLAIM_CODEC = StreamCodec.of(
            (buf, claim) -> {
                buf.writeUtf(claim.dimension());
                buf.writeUtf(claim.name());
                buf.writeVarInt(claim.minChunkX());
                buf.writeVarInt(claim.maxChunkX());
                buf.writeVarInt(claim.minChunkZ());
                buf.writeVarInt(claim.maxChunkZ());
                buf.writeBoolean(claim.adminPoi());
                buf.writeUtf(claim.ownerName());
                buf.writeUtf(claim.liegeName());
                buf.writeBoolean(claim.vassalized());
                buf.writeUtf(claim.outputs());
                buf.writeLong(claim.balance());
                buf.writeUtf(claim.storedOutputs());
                buf.writeVarInt(claim.coreX());
                buf.writeVarInt(claim.coreY());
                buf.writeVarInt(claim.coreZ());
                buf.writeBoolean(claim.viewerVassal());
                buf.writeUtf(claim.holdingInfo());
            },
            buf -> new MapClaim(
                    buf.readUtf(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readUtf(),
                    buf.readUtf(), buf.readBoolean(), buf.readUtf(), buf.readLong(),
                    buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readUtf()));
    private static final StreamCodec<RegistryFriendlyByteBuf, SiegeChunk> SIEGE_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SiegeChunk::dimension,
            ByteBufCodecs.VAR_INT, SiegeChunk::chunkX,
            ByteBufCodecs.VAR_INT, SiegeChunk::chunkZ,
            ByteBufCodecs.BOOL, SiegeChunk::secured,
            SiegeChunk::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, ClaimMapSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.collection(ArrayList::new, CLAIM_CODEC), ClaimMapSyncPayload::claims,
            ByteBufCodecs.collection(ArrayList::new, SIEGE_CODEC), ClaimMapSyncPayload::siegeChunks,
            ClaimMapSyncPayload::new);

    public ClaimMapSyncPayload { claims = List.copyOf(claims); siegeChunks = List.copyOf(siegeChunks); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public record MapClaim(String dimension, String name, int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ, boolean adminPoi, String ownerName, String liegeName, boolean vassalized, String outputs, long balance, String storedOutputs, int coreX, int coreY, int coreZ, boolean viewerVassal, String holdingInfo) {
        public MapClaim(String dimension, String name, int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ, boolean adminPoi, String ownerName, String liegeName, boolean vassalized, String outputs, long balance, String storedOutputs, int coreX, int coreY, int coreZ, boolean viewerVassal) {
            this(dimension,name,minChunkX,maxChunkX,minChunkZ,maxChunkZ,adminPoi,ownerName,liegeName,vassalized,outputs,balance,storedOutputs,coreX,coreY,coreZ,viewerVassal,"");
        }
    }
    /** secured=true marks a chunk already captured during an ongoing siege campaign. */
    public record SiegeChunk(String dimension, int chunkX, int chunkZ, boolean secured) { }
}
