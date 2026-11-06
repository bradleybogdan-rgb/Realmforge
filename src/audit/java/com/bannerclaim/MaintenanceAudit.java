package com.bannerclaim;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** Regression checks for travel precision and actual patrol packet round trips. */
public final class MaintenanceAudit {
    private static void require(boolean condition,String message) {
        if(!condition)throw new AssertionError(message);
    }
    private static double march(int interval,int elapsed,int target) {
        int block=0;
        double remainder=0;
        long remaining=834;
        for(int time=0;time<elapsed;) {
            int step=Math.min(interval,elapsed-time);
            double next=PatrolTravel.advance(block+remainder,target,step,remaining);
            block=(int)Math.round(next);
            remainder=next-block;
            remaining=Math.max(0,remaining-step);
            time+=step;
        }
        return block+remainder;
    }
    private static void travel() {
        for(int target:new int[]{100,-100}) {
            double expected=target*500.0/834;
            for(int interval:new int[]{1,5,20,40,100,500}) {
                require(Math.abs(march(interval,500,target)-expected)<1e-9,
                    "Map refresh rate changes travel at interval "+interval);
                require(march(interval,834,target)==target,"March did not arrive on time");
                require(march(interval,1000,target)==target,"March overshot destination");
            }
        }
        require(PatrolTravel.advance(10,100,0,100)==10,"Zero elapsed time moved a patrol");
        require(PatrolTravel.advance(10,100,40,0)==100,"Zero-duration march did not finish");
    }
    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
    }
    private static void snapshots() {
        var entry=new PatrolSnapshot.Entry("Watch","minecraft:overworld",1,64,2,10,false,42,
            "x".repeat(700),false,"LINE","MOVE",1,64,2,100,64,100,"x".repeat(3000));
        List<PatrolSnapshot.Entry> entries=new ArrayList<>();
        List<PatrolSnapshot.Marker> markers=new ArrayList<>();
        for(int i=0;i<129;i++)entries.add(entry);
        String longLabel="BATTLE: "+"Long company name vs ".repeat(15);
        for(int i=0;i<257;i++)markers.add(new PatrolSnapshot.Marker(longLabel+i,
            "minecraft:overworld",i,2,0xFFFFFFFF,"x".repeat(2000)));
        var b=buffer();
        try {
            PatrolSnapshot.STREAM_CODEC.encode(b,new PatrolSnapshot(entries,markers));
            PatrolSnapshot decoded=PatrolSnapshot.STREAM_CODEC.decode(b);
            require(decoded.patrols().size()==129,"Patrol entries lost or misaligned");
            require(decoded.markers().size()==257,"Markers lost or misaligned");
            require(b.readableBytes()==0,"Packet has trailing unread records");
            require(decoded.markers().get(256).x()==256,"Marker coordinates corrupted");
            require(decoded.patrols().get(0).composition().length()==512,"Composition not bounded");
            require(decoded.markers().get(0).details().length()==1024,"Details not bounded");
            require(decoded.markers().get(0).name().equals(PatrolSnapshot.markerLabel(longLabel+0)),
                "Battle label and report lookup disagree");
            require(!decoded.markers().get(0).name().equals(decoded.markers().get(1).name()),
                "Shortened battle labels collided");
        } finally { b.release(); }
        for(int invalid:new int[]{-1,4097}) {
            b=buffer();
            try {
                b.writeVarInt(invalid);
                try {
                    PatrolSnapshot.STREAM_CODEC.decode(b);
                    throw new AssertionError("Invalid count accepted: "+invalid);
                } catch(IllegalArgumentException expected) { }
            } finally { b.release(); }
        }
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void sessions() throws ReflectiveOperationException {
        // Seed representative caches from two subsystems, then exercise the actual
        // stop handler. No saved world data should be needed to release a session.
        var zones=PatrolManager.class.getDeclaredField("BATTLE_ZONES");
        zones.setAccessible(true);
        var scouts=ClaimMapNetwork.class.getDeclaredField("PENDING_SCOUTS");
        scouts.setAccessible(true);
        ((java.util.Map)zones.get(null)).put("old-world",null);
        ((java.util.Map)scouts.get(null)).put(java.util.UUID.randomUUID(),null);
        ServerSessionState.clearSession(null);
        require(((java.util.Map)zones.get(null)).isEmpty(),"Old battlezones survived shutdown");
        require(((java.util.Map)scouts.get(null)).isEmpty(),"Old scouting jobs survived shutdown");
        ServerSessionState.clearSession(null); // shutdown cleanup must be idempotent
    }
    private static void otherSnapshots() {
        var b=buffer();
        try {
            List<String> names=java.util.Collections.nCopies(1001,"Member");
            var payload=new DiplomacySnapshotPayload("team","Kingdom",true,"green",names,
                List.of("invite"),List.of(new DiplomacySnapshotPayload.Kingdom("other","Other","red","WAR","azure_lion",List.of("The Great Host"))),"feudal_monarchy","oathbreakers","cautious","azure_lion",List.of("The Golden Crown"));
            DiplomacySnapshotPayload.STREAM_CODEC.encode(b,payload);
            require(DiplomacySnapshotPayload.STREAM_CODEC.decode(b).equals(payload),"Large diplomacy packet misaligned");
            require(b.readableBytes()==0,"Diplomacy packet has trailing records");
        } finally { b.release(); }
        b=buffer();
        try {
            var payload=new BattleReportPayload("Battle",java.util.Collections.nCopies(301,"Report line"));
            BattleReportPayload.STREAM_CODEC.encode(b,payload);
            require(BattleReportPayload.STREAM_CODEC.decode(b).equals(payload),"Large battle report truncated");
            require(b.readableBytes()==0,"Battle report has trailing records");
        } finally { b.release(); }
    }
    public static void main(String[] args) throws ReflectiveOperationException {
        travel();snapshots();otherSnapshots();sessions();
        System.out.println("Maintenance audit passed: refresh-independent travel, arrival, large snapshot round trips, text limits, invalid counts and server-session cleanup");
    }
}
