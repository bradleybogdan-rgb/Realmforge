package com.bannerclaim.ascendancy.network;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-authoritative state for a compact bar directly above the XP bar.
 * Client interpolates only timers; never computes actual cooldown eligibility.
 * Mode 0 = idle, 1 = accelerating Slam, 2 = summoned Swarm, 3 = Veil.
 */
public record VampireAbilityHudPayload(byte mode,int remaining,int total,
        int swarmCount,int swarmCapacity,List<Cooldown> cooldowns,Technique technique)
        implements CustomPacketPayload {
    public record Cooldown(String abilityId,int remaining,int total) { }
    public record Technique(String name,String prompt,int remaining,int total,boolean ready) { }
    public VampireAbilityHudPayload(byte mode,int remaining,int total,int count,int capacity,List<Cooldown> cooldowns){
        this(mode,remaining,total,count,capacity,cooldowns,null);
    }
    public static final Type<VampireAbilityHudPayload> TYPE=new Type<>(
            ResourceLocation.fromNamespaceAndPath("bannerclaim","vampire_ability_hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf,VampireAbilityHudPayload> STREAM_CODEC=
            StreamCodec.of((buf,p)->{
                buf.writeByte(p.mode());
                buf.writeVarInt(Math.max(0,p.remaining()));
                buf.writeVarInt(Math.max(0,p.total()));
                buf.writeVarInt(Math.max(0,p.swarmCount()));
                buf.writeVarInt(Math.max(0,p.swarmCapacity()));
                buf.writeVarInt(Math.min(12,p.cooldowns().size()));
                for(int i=0;i<Math.min(12,p.cooldowns().size());i++) {
                    Cooldown c=p.cooldowns().get(i);
                    buf.writeUtf(c.abilityId(),64);
                    buf.writeVarInt(Math.max(0,c.remaining()));
                    buf.writeVarInt(Math.max(0,c.total()));
                }
                Technique technique=p.technique();
                buf.writeBoolean(technique!=null);
                if(technique!=null){
                    buf.writeUtf(technique.name(),32);buf.writeUtf(technique.prompt(),40);
                    buf.writeVarInt(technique.remaining());buf.writeVarInt(technique.total());
                    buf.writeBoolean(technique.ready());
                }
            },buf->{
                byte mode=buf.readByte();
                int remaining=buf.readVarInt(),total=buf.readVarInt();
                int count=buf.readVarInt(),capacity=buf.readVarInt();
                int size=buf.readVarInt();
                if(mode<0||mode>3||remaining<0||total<0||count<0||count>5
                        ||capacity<0||capacity>5||size<0||size>12)
                    throw new IllegalArgumentException("Invalid Vampire ability HUD data");
                List<Cooldown> skills=new ArrayList<>(size);
                for(int i=0;i<size;i++) {
                    String id=buf.readUtf(64);
                    int time=buf.readVarInt(),max=buf.readVarInt();
                    if(time<0||max<0||time>24000||max>24000)
                        throw new IllegalArgumentException("Invalid Vampire cooldown");
                    skills.add(new Cooldown(id,time,max));
                }
                Technique technique=null;
                if(buf.readBoolean()){
                    String name=buf.readUtf(32),prompt=buf.readUtf(40);
                    int left=buf.readVarInt(),max=buf.readVarInt();
                    if(left<0||max<1||max>600||left>max)throw new IllegalArgumentException("Invalid technique timer");
                    technique=new Technique(name,prompt,left,max,buf.readBoolean());
                }
                return new VampireAbilityHudPayload(mode,remaining,total,count,capacity,List.copyOf(skills),technique);
            });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
