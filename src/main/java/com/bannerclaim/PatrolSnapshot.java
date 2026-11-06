package com.bannerclaim;

import java.util.List;
import java.util.ArrayList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PatrolSnapshot(List<Entry> patrols, List<Marker> markers) implements CustomPacketPayload {
    public record Marker(String name, String dimension, int x, int z, int color, String details) {
        public Marker { name=markerLabel(name); }
        public Marker(String name,String dimension,int x,int z,int color){this(name,dimension,x,z,color,"");}
    }
    // Keep the packet label and the server's report lookup identical.
    static String markerLabel(String label) {
        return label.length()<=100 ? label : label.substring(0,88)+" #"+Integer.toUnsignedString(label.hashCode(),36);
    }
    private static String text(String value,int limit) {
        return value.length()<=limit ? value : value.substring(0,limit);
    }
    private static int readCount(RegistryFriendlyByteBuf b) {
        int count=b.readVarInt();
        // Clamping leaves unread records in the buffer and corrupts the next field.
        if(count<0||count>4096)throw new IllegalArgumentException("Invalid patrol snapshot count: "+count);
        return count;
    }
    public record Entry(String name, String dimension, int x, int y, int z, int soldiers, boolean deployed, long remainingSeconds, String composition, boolean combat, String role, String order, int originX, int originY, int originZ, int targetX, int targetY, int targetZ, String combatInfo) { }
    public static final Type<PatrolSnapshot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "patrol_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatrolSnapshot> STREAM_CODEC = StreamCodec.of(
        (b,p) -> { b.writeVarInt(p.patrols().size()); for (Entry e : p.patrols()) { b.writeUtf(e.name(),48); b.writeUtf(e.dimension(),128); b.writeInt(e.x()); b.writeInt(e.y()); b.writeInt(e.z()); b.writeVarInt(e.soldiers()); b.writeBoolean(e.deployed()); b.writeVarLong(e.remainingSeconds()); b.writeUtf(text(e.composition(),512),512); b.writeBoolean(e.combat()); b.writeUtf(e.role(),24); b.writeUtf(e.order(),24); b.writeInt(e.originX()); b.writeInt(e.originY()); b.writeInt(e.originZ()); b.writeInt(e.targetX()); b.writeInt(e.targetY()); b.writeInt(e.targetZ()); b.writeUtf(text(e.combatInfo(),2048),2048); } b.writeVarInt(p.markers().size()); for(Marker m:p.markers()){b.writeUtf(m.name(),100);b.writeUtf(m.dimension(),128);b.writeInt(m.x());b.writeInt(m.z());b.writeInt(m.color());b.writeUtf(text(m.details(),1024),1024);} },
        b -> { int n = readCount(b); List<Entry> entries = new ArrayList<>(); for(int i=0;i<n;i++) entries.add(new Entry(b.readUtf(48),b.readUtf(128),b.readInt(),b.readInt(),b.readInt(),b.readVarInt(),b.readBoolean(),b.readVarLong(),b.readUtf(512),b.readBoolean(),b.readUtf(24),b.readUtf(24),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readUtf(2048))); int mcount=readCount(b);List<Marker> markers=new ArrayList<>();for(int i=0;i<mcount;i++)markers.add(new Marker(b.readUtf(100),b.readUtf(128),b.readInt(),b.readInt(),b.readInt(),b.readUtf(1024)));return new PatrolSnapshot(entries,markers); });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
