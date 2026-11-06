package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Actual virtual troop roster, not an inferred single silhouette category.
 * Each distinct recruitment item is represented by an ID and a troop count.
 * Both sides MUST run the same Realmforge build (network format changed).
 */
public record RegimentVirtualLODTransfer(List<Company> companies) implements CustomPacketPayload {
    static final int MAX=128, MAX_TYPES=32;
    public record Unit(String id,int count){}
    public record Company(String id,float x,float y,float z,float yaw,int size,int kind,List<Unit> units){}
    static List<Unit> roster(List<String> ids){
        Map<String,Integer> counts=new LinkedHashMap<>();
        for(String id:ids){
            if(id==null||id.isBlank())continue;
            if(counts.size()>=MAX_TYPES&&!counts.containsKey(id))continue;
            counts.merge(id,1,Integer::sum);
        }
        List<Unit> result=new ArrayList<>();
        for(var e:counts.entrySet())result.add(new Unit(e.getKey(),e.getValue()));
        return result;
    }
    public static final Type<RegimentVirtualLODTransfer> TYPE=new Type<>(
        ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"regiment_virtual_lod"));
    public static final StreamCodec<RegistryFriendlyByteBuf,RegimentVirtualLODTransfer> STREAM_CODEC=StreamCodec.of(
        (b,p)->{int n=Math.min(MAX,p.companies().size());b.writeVarInt(n);
            for(int i=0;i<n;i++){
                Company c=p.companies().get(i);b.writeUtf(c.id(),128);
                b.writeFloat(c.x());b.writeFloat(c.y());b.writeFloat(c.z());b.writeFloat(c.yaw());b.writeVarInt(c.size());b.writeByte(c.kind());
                int types=Math.min(MAX_TYPES,c.units().size());b.writeVarInt(types);
                for(int j=0;j<types;j++){
                    Unit u=c.units().get(j);b.writeUtf(u.id(),128);b.writeVarInt(Math.max(1,Math.min(256,u.count())));
                }
            }},
        b->{int n=b.readVarInt();if(n<0||n>MAX)throw new IllegalArgumentException("Invalid virtual companies: "+n);
            List<Company> list=new ArrayList<>(n);
            for(int i=0;i<n;i++){
                String id=b.readUtf(128);float x=b.readFloat(),y=b.readFloat(),z=b.readFloat(),yaw=b.readFloat();
                int size=b.readVarInt(),kind=b.readUnsignedByte(),types=b.readVarInt();
                if(size<0||size>4096||types<0||types>MAX_TYPES)throw new IllegalArgumentException("Bad virtual LOD roster");
                List<Unit> units=new ArrayList<>(types);
                for(int j=0;j<types;j++){
                    String unit=b.readUtf(128);int count=b.readVarInt();
                    if(count<1||count>256)throw new IllegalArgumentException("Bad virtual unit count");
                    units.add(new Unit(unit,count));
                }
                list.add(new Company(id,x,y,z,yaw,size,kind,units));
            }
            return new RegimentVirtualLODTransfer(list);});
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
