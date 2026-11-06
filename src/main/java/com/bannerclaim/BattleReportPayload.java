package com.bannerclaim;
import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record BattleReportPayload(String title,List<String> lines) implements CustomPacketPayload {
 private static int readCount(RegistryFriendlyByteBuf b){int n=b.readVarInt();if(n<0||n>4096)throw new IllegalArgumentException("Invalid battle report line count: "+n);return n;}
 public static final Type<BattleReportPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"battle_report"));
 public static final StreamCodec<RegistryFriendlyByteBuf,BattleReportPayload> STREAM_CODEC=StreamCodec.of(
 (b,p)->{b.writeUtf(p.title(),160);b.writeVarInt(p.lines().size());for(String line:p.lines())b.writeUtf(line,512);},
 b->{String title=b.readUtf(160);int n=readCount(b);List<String> lines=new ArrayList<>();for(int i=0;i<n;i++)lines.add(b.readUtf(512));return new BattleReportPayload(title,lines);});
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
