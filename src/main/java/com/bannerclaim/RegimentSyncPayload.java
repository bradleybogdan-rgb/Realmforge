package com.bannerclaim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Bounded roster of companies in the current dimension. Heraldry design codes
 * can now contain many layers, so a packet-local palette transmits each unique
 * royal standard once rather than repeating a ~500-byte recipe per company.
 */
public record RegimentSyncPayload(List<Entry> companies) implements CustomPacketPayload {
    public record Entry(UUID id,String name,double x,double y,double z,int soldiers,boolean shared,
        double heading,int columns,int rows,String role,String formation,String heraldry) {
        boolean isDragon(){return formation.equals("dragon")||followingDragon();}
        boolean followingDragon(){return formation.equals("dragon_follow");}
        double bannerY(){return y+(isDragon()?2.25:5);}
        double bannerAimY(){return bannerY()+(isDragon()?1.25:0);}
    }
    public static final Type<RegimentSyncPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"regiment_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RegimentSyncPayload> STREAM_CODEC=StreamCodec.of(
        (b,p)->{
            Map<String,Integer> designs=new LinkedHashMap<>();
            for(Entry e:p.companies())designs.computeIfAbsent(e.heraldry(),k->designs.size());
            b.writeVarInt(designs.size());
            for(String design:designs.keySet())b.writeUtf(design,HeraldryStudioRecipe.MAX_ENCODED);
            b.writeVarInt(p.companies().size());
            for(Entry e:p.companies()){
                b.writeUUID(e.id());b.writeUtf(e.name(),48);
                b.writeDouble(e.x());b.writeDouble(e.y());b.writeDouble(e.z());
                b.writeVarInt(e.soldiers());b.writeBoolean(e.shared());b.writeDouble(e.heading());
                b.writeVarInt(e.columns());b.writeVarInt(e.rows());b.writeUtf(e.role(),24);
                b.writeUtf(e.formation(),32);b.writeVarInt(designs.get(e.heraldry()));
            }
        },
        b->{
            int d=b.readVarInt();if(d<0||d>128)throw new IllegalArgumentException("Invalid heraldry palette size");
            List<String> designs=new ArrayList<>(d);
            for(int i=0;i<d;i++)designs.add(b.readUtf(HeraldryStudioRecipe.MAX_ENCODED));
            int n=b.readVarInt();if(n<0||n>128)throw new IllegalArgumentException("Too many regiment markers");
            List<Entry> entries=new ArrayList<>(n);
            for(int i=0;i<n;i++){
                UUID id=b.readUUID();String name=b.readUtf(48);
                double x=b.readDouble(),y=b.readDouble(),z=b.readDouble();
                int soldiers=b.readVarInt();boolean shared=b.readBoolean();double heading=b.readDouble();
                int columns=b.readVarInt(),rows=b.readVarInt();String role=b.readUtf(24);
                String formation=b.readUtf(32);int index=b.readVarInt();
                if(index<0||index>=d)throw new IllegalArgumentException("Invalid heraldry palette index");
                entries.add(new Entry(id,name,x,y,z,soldiers,shared,heading,columns,rows,role,formation,designs.get(index)));
            }
            return new RegimentSyncPayload(entries);
        });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
