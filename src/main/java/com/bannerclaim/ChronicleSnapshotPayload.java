package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Bounded, server-filtered news. Never sends undiscovered chronicle events to the client. */
public record ChronicleSnapshotPayload(String mode, String heading, String footer, List<Entry> entries,
                                       List<RenownRegion> renownRegions,int totalRenown,int totalNotoriety)
        implements CustomPacketPayload {
    /** heardIn is a display-only label of the FIRST village where this was learned.
     * No raw undiscovered fact or village intelligence is sent to the client. */
    public record Entry(String category, String title, String detail, String source,
                        long day, String heardIn, String region) {
        public Entry(String category, String title, String detail, String source,
                     long day, String heardIn) {
            this(category, title, detail, source, day, heardIn, "Unattributed");
        }
    }
    /** Live server-computed regional fame. The client never guesses scores from prose. */
    public record RenownRegion(String kingdom, int score, String tier, String title,
                               int diplomacy, int majorKinds, int epicKinds, int notoriety, String titleDetails) {}
    public ChronicleSnapshotPayload(String mode, String heading, String footer, List<Entry> entries) {
        this(mode, heading, footer, entries, List.of());
    }
    public ChronicleSnapshotPayload(String mode,String heading,String footer,List<Entry> entries,List<RenownRegion> regions){
        this(mode,heading,footer,entries,regions,0,0);
    }
    public static final Type<ChronicleSnapshotPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "chronicle_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChronicleSnapshotPayload> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> {
            buf.writeUtf(packet.mode(), 24);
            buf.writeUtf(packet.heading(), 120);
            buf.writeUtf(packet.footer(), 240);
            buf.writeVarInt(packet.entries().size());
            for (Entry e : packet.entries()) {
                buf.writeUtf(e.category(), 32);
                buf.writeUtf(e.title(), 180);
                buf.writeUtf(e.detail(), 900);
                buf.writeUtf(e.source(), 120);
                buf.writeVarLong(e.day());
                buf.writeUtf(e.heardIn(), 140);
                buf.writeUtf(e.region(), 120);
            }
            buf.writeVarInt(packet.renownRegions().size());
            for (RenownRegion r : packet.renownRegions()) {
                buf.writeUtf(r.kingdom(), 100);
                buf.writeVarInt(r.score());
                buf.writeUtf(r.tier(), 60);
                buf.writeUtf(r.title(), 140);
                buf.writeVarInt(r.diplomacy());
                buf.writeVarInt(r.majorKinds());
                buf.writeVarInt(r.epicKinds());
                buf.writeVarInt(r.notoriety());
                buf.writeUtf(r.titleDetails(),2000);
            }
            buf.writeVarInt(packet.totalRenown());buf.writeVarInt(packet.totalNotoriety());
        }, buf -> {
            String mode = buf.readUtf(24), heading = buf.readUtf(120), footer = buf.readUtf(240);
            int count = buf.readVarInt();
            if (count < 0 || count > 128) throw new IllegalArgumentException("Invalid chronicle entry count");
            List<Entry> entries = new ArrayList<>(count);
            for (int i = 0; i < count; i++) entries.add(new Entry(
                buf.readUtf(32), buf.readUtf(180), buf.readUtf(900), buf.readUtf(120),
                buf.readVarLong(), buf.readUtf(140), buf.readUtf(120)));
            int regions = buf.readVarInt();
            if (regions < 0 || regions > 64) throw new IllegalArgumentException("Invalid renown region count");
            List<RenownRegion> renown = new ArrayList<>(regions);
            for (int i = 0; i < regions; i++) renown.add(new RenownRegion(
                buf.readUtf(100), buf.readVarInt(), buf.readUtf(60), buf.readUtf(140),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), Math.max(0,Math.min(100,buf.readVarInt())),buf.readUtf(2000)));
            return new ChronicleSnapshotPayload(mode, heading, footer, entries, renown,
                Math.max(0,Math.min(100,buf.readVarInt())),Math.max(0,Math.min(100,buf.readVarInt())));
        });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
