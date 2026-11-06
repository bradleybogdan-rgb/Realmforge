package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record DiplomacySnapshotPayload(String myTeam, String displayName, boolean leader, String color, List<String> members,
        List<String> invites, List<Kingdom> kingdoms, String primary, String secondary, String personality, String heraldry, List<String> myStandings) implements CustomPacketPayload {
    public record Kingdom(String id, String name, String color, String relation, String heraldry, List<String> standings) {}
    private static int readCount(RegistryFriendlyByteBuf buf) {
        int count=buf.readVarInt();
        if(count<0||count>10000)throw new IllegalArgumentException("Invalid diplomacy list count: "+count);
        return count;
    }
    private static void writeStandings(RegistryFriendlyByteBuf buf,List<String> values){
        int size=Math.min(8,values.size());buf.writeVarInt(size);
        for(int i=0;i<size;i++)buf.writeUtf(values.get(i),256);
    }
    private static List<String> readStandings(RegistryFriendlyByteBuf buf){
        int size=buf.readVarInt();if(size<0||size>8)throw new IllegalArgumentException("Invalid standings count");
        List<String> values=new ArrayList<>();for(int i=0;i<size;i++)values.add(buf.readUtf(256));return values;
    }
    public static final Type<DiplomacySnapshotPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID, "diplomacy_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DiplomacySnapshotPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            buf.writeUtf(p.myTeam); buf.writeUtf(p.displayName); buf.writeBoolean(p.leader); buf.writeUtf(p.color);
            buf.writeUtf(p.primary);buf.writeUtf(p.secondary);buf.writeUtf(p.personality);buf.writeUtf(p.heraldry);
            writeStandings(buf,p.myStandings);
            buf.writeVarInt(p.members.size()); for (String s : p.members) buf.writeUtf(s);
            buf.writeVarInt(p.invites.size()); for (String s : p.invites) buf.writeUtf(s);
            buf.writeVarInt(p.kingdoms.size());
            for (Kingdom k : p.kingdoms) { buf.writeUtf(k.id); buf.writeUtf(k.name); buf.writeUtf(k.color); buf.writeUtf(k.relation);buf.writeUtf(k.heraldry);writeStandings(buf,k.standings); }
        }, buf -> {
            String mine = buf.readUtf(); String displayName = buf.readUtf(); boolean leader = buf.readBoolean(); String color = buf.readUtf();
            String primary=buf.readUtf(),secondary=buf.readUtf(),personality=buf.readUtf(),heraldry=buf.readUtf();
            List<String> mineStandings=readStandings(buf);
            int count = readCount(buf); List<String> members = new ArrayList<>();
            for (int i=0;i<count;i++) members.add(buf.readUtf());
            count = readCount(buf); List<String> invites = new ArrayList<>();
            for (int i=0;i<count;i++) invites.add(buf.readUtf());
            count = readCount(buf); List<Kingdom> kingdoms = new ArrayList<>();
            for (int i=0;i<count;i++) kingdoms.add(new Kingdom(buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(),buf.readUtf(),readStandings(buf)));
            return new DiplomacySnapshotPayload(mine, displayName, leader, color, members, invites, kingdoms,primary,secondary,personality,heraldry,mineStandings);
        });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
