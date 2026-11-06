package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Only the requesting player's missions and selected private report cross the wire. */
public record SpySnapshotPayload(long now,String status,List<Target> targets,List<Mission> missions,
        List<Report> reports,String selected,List<String> lines,List<SpyPosition> positions) implements CustomPacketPayload {
    public SpySnapshotPayload(long now,String status,List<Target> targets,List<Mission> missions,List<Report> reports,String selected,List<String> lines){this(now,status,targets,missions,reports,selected,lines,List.of());}
    public record Target(String id,String name,String kind) {}
    public record Mission(String id,String name,String topic,long due) {}
    public record Report(String id,String name,String topic,long observed) {}
    public static final Type<SpySnapshotPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"spy_snapshot"));
    private static int count(RegistryFriendlyByteBuf b,int max) {
        int n=b.readVarInt();if(n<0||n>max)throw new IllegalArgumentException("Invalid spy snapshot count: "+n);return n;
    }
    public static final StreamCodec<RegistryFriendlyByteBuf,SpySnapshotPayload> STREAM_CODEC=StreamCodec.of(
        (b,p)->{
            b.writeLong(p.now);b.writeUtf(p.status,240);
            b.writeVarInt(p.targets.size());for(var t:p.targets){b.writeUtf(t.id,80);b.writeUtf(t.name,120);b.writeUtf(t.kind,16);}
            b.writeVarInt(p.missions.size());for(var m:p.missions){b.writeUtf(m.id,36);b.writeUtf(m.name,120);b.writeUtf(m.topic,24);b.writeLong(m.due);}
            b.writeVarInt(p.reports.size());for(var r:p.reports){b.writeUtf(r.id,36);b.writeUtf(r.name,120);b.writeUtf(r.topic,24);b.writeLong(r.observed);}
            b.writeUtf(p.selected,36);b.writeVarInt(p.lines.size());for(String line:p.lines)b.writeUtf(line,512);
            b.writeVarInt(p.positions.size());for(var point:p.positions){b.writeUtf(point.name(),120);b.writeUtf(point.dimension(),128);b.writeInt(point.x());b.writeInt(point.y());b.writeInt(point.z());}
        },b->{
            long now=b.readLong();String status=b.readUtf(240);
            List<Target> targets=new ArrayList<>();int n=count(b,1024);for(int i=0;i<n;i++)targets.add(new Target(b.readUtf(80),b.readUtf(120),b.readUtf(16)));
            List<Mission> missions=new ArrayList<>();n=count(b,SpyRules.MAX_ACTIVE);for(int i=0;i<n;i++)missions.add(new Mission(b.readUtf(36),b.readUtf(120),b.readUtf(24),b.readLong()));
            List<Report> reports=new ArrayList<>();n=count(b,SpyRules.MAX_REPORTS);for(int i=0;i<n;i++)reports.add(new Report(b.readUtf(36),b.readUtf(120),b.readUtf(24),b.readLong()));
            String selected=b.readUtf(36);List<String> lines=new ArrayList<>();n=count(b,SpyRules.MAX_LINES);for(int i=0;i<n;i++)lines.add(b.readUtf(512));
            List<SpyPosition> positions=new ArrayList<>();n=count(b,256);for(int i=0;i<n;i++)positions.add(new SpyPosition(b.readUtf(120),b.readUtf(128),b.readInt(),b.readInt(),b.readInt()));
            return new SpySnapshotPayload(now,status,targets,missions,reports,selected,lines,positions);
        });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
