package com.bannerclaim;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** Actual mission-state persistence, admission, completion and private codec regressions. */
public final class SpyAudit {
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static SpyManager.Mission mission(String target,SpyRules.Topic topic,long due){
        return new SpyManager.Mission(UUID.randomUUID(),target,"Test kingdom",topic,due,topic.cost);
    }
    private static SpyManager.Completion complete(SpyManager.Mission m,long now){
        return new SpyManager.Completion(new SpyManager.Report(m.id(),m.name(),m.topic(),now,List.of("Treasury observed: 777")),0);
    }
    private static void missions(){
        var account=new SpyManager.Account();var job=mission("npc:test",SpyRules.Topic.ECONOMY,1200);
        require(!account.rejection(job.target(),job.topic(),149,job.topic().cost).isEmpty(),"Underfunded purchase accepted");
        require(account.rejection(job.target(),job.topic(),150,job.topic().cost).isEmpty(),"Exact-price purchase rejected");
        account.missions.add(job);
        require(!account.rejection(job.target(),job.topic(),999,job.topic().cost).isEmpty(),"Duplicate assignment accepted");
        require(account.rejection("npc:other",job.topic(),999,job.topic().cost).isEmpty(),"Different kingdom wrongly blocked");
        AtomicInteger observations=new AtomicInteger();
        require(account.finishDue(1199,m->{observations.incrementAndGet();return complete(m,1199);}).isEmpty(),"Early intelligence leaked");
        require(observations.get()==0,"Report gathered before completion");
        var restored=SpyManager.Account.load(account.save());
        require(restored.missions.equals(account.missions),"Pending mission changed across NBT round trip");
        require(restored.finishDue(1200,m->{observations.incrementAndGet();return complete(m,1200);}).size()==1,"Due mission did not complete");
        require(restored.missions.isEmpty()&&restored.reports.size()==1,"Mission remained active after delivery");
        require(restored.finishDue(1300,m->{throw new AssertionError("Report generated twice");}).isEmpty(),"Duplicate completion");
        require(observations.get()==1,"Wrong number of observations");
        var afterRestart=SpyManager.Account.load(restored.save());
        require(afterRestart.reports.equals(restored.reports),"Archived report changed across restart");
        require(afterRestart.selected(UUID.randomUUID().toString()).id().equals(job.id()),"Foreign report ID accessed outside account");
        for(int i=0;i<2;i++)account.missions.add(mission("npc:"+i,SpyRules.Topic.STRATEGY,2000));
        require(!account.rejection("new",SpyRules.Topic.CULTURE,9999,SpyRules.Topic.CULTURE.cost).isEmpty(),"Active mission cap bypassed");
        var missing=new SpyManager.Account();missing.missions.add(job);
        missing.finishDue(1200,m->new SpyManager.Completion(complete(m,1200).report(),m.paid()));
        require(missing.refund==job.paid(),"Dissolved target fee not refunded");
        missing=SpyManager.Account.load(missing.save());require(missing.refund==job.paid(),"Offline refund lost across restart");
        for(int i=0;i<30;i++)missing.archive(new SpyManager.Report(UUID.randomUUID(),"K",SpyRules.Topic.CULTURE,i,List.of("fact")));
        require(missing.reports.size()==24&&missing.reports.get(0).observed()==29,"Report retention not bounded/newest first");
        var state=new SpyManager.State();UUID first=UUID.randomUUID(),second=UUID.randomUUID();
        state.accounts.put(first,restored);state.accounts.put(second,missing);
        var loaded=SpyManager.State.load(state.save(new CompoundTag(),null),null);
        require(loaded.accounts.size()==2,"Accounts lost in world save");
        require(!loaded.accounts.get(first).reports.contains(loaded.accounts.get(second).reports.get(0)),"Private archives merged");
    }
    private static RegistryFriendlyByteBuf buffer(){return new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);}
    private static void packets(){
        var b=buffer();
        try {
            var action=new SpyActionPayload("hire","npc:"+UUID.randomUUID(),"ECONOMY","");
            SpyActionPayload.STREAM_CODEC.encode(b,action);require(SpyActionPayload.STREAM_CODEC.decode(b).equals(action),"Spy request round trip");
            require(b.readableBytes()==0,"Request trailing bytes");
        }finally{b.release();}
        b=buffer();try{
            List<SpySnapshotPayload.Report> reports=new ArrayList<>();
            for(int i=0;i<24;i++)reports.add(new SpySnapshotPayload.Report(UUID.randomUUID().toString(),"Kingdom "+i,"MILITARY",100+i));
            var snapshot=new SpySnapshotPayload(100,"Private",List.of(new SpySnapshotPayload.Target("npc:test","Test","NPC kingdom")),
                List.of(new SpySnapshotPayload.Mission(UUID.randomUUID().toString(),"Test","CULTURE",1200)),reports,reports.get(0).id(),java.util.Collections.nCopies(256,"x".repeat(512)),
                List.of(new SpyPosition("Northern Watch","minecraft:the_nether",-123,72,456)));
            SpySnapshotPayload.STREAM_CODEC.encode(b,snapshot);require(SpySnapshotPayload.STREAM_CODEC.decode(b).equals(snapshot),"Full spy report round trip");
            require(b.readableBytes()==0,"Snapshot trailing bytes");
        }finally{b.release();}
        b=buffer();try{
            b.writeLong(0);b.writeUtf("",240);b.writeVarInt(-1);
            try{SpySnapshotPayload.STREAM_CODEC.decode(b);throw new AssertionError("Negative target count accepted");}catch(IllegalArgumentException expected){}
        }finally{b.release();}
    }
    private static void facts(){
        var kingdom=new NpcKingdomManager.Kingdom("Test realm");kingdom.culture="elvish";
        kingdom.nextDecision="Rebuild depleted garrisons";kingdom.campaignTarget="Rival";kingdom.militaryPlan="Defend the northern bridge";
        var target=new SpyManager.Target("npc:"+kingdom.kingdomId,kingdom.name,"npc:test",kingdom);
        String intent=String.join("\n",SpyIntelligence.collect(null,UUID.randomUUID(),target,SpyRules.Topic.INTENT,24042));
        require(intent.contains(kingdom.nextDecision)&&intent.contains("Rival"),"Intent report not based on actual state");
        String strategy=String.join("\n",SpyIntelligence.collect(null,UUID.randomUUID(),target,SpyRules.Topic.STRATEGY,24042));
        require(strategy.contains(kingdom.militaryPlan),"Strategy report invented or missing plan");
        var culture=SpyIntelligence.collect(null,UUID.randomUUID(),target,SpyRules.Topic.CULTURE,24042);
        require(culture.stream().anyMatch(s->s.contains("elvish")),"Culture missing");
        require(culture.stream().allMatch(s->s.length()<=512)&&culture.size()<=256,"Report limits exceeded");
        require(SpyRules.Topic.parse("FAKE")==null,"Unknown mission type accepted");
    }
    private static void positions(){
        var point=new SpyPosition("Watch","minecraft:overworld",12,90,-34);
        var account=new SpyManager.Account();
        var report=new SpyManager.Report(UUID.randomUUID(),"Realm",SpyRules.Topic.POSITIONS,24000,List.of("Archived observation"),List.of(point));
        account.archive(report);
        require(SpyManager.Account.load(account.save()).reports.get(0).equals(report),"Observed coordinates not preserved in NBT");
        List<String> legacy=List.of("North Watch: minecraft:overworld at -12, 34; 10 soldiers; MOVE; destination 100, 200; marching.",
            "Realm-1: minecraft:the_nether at 50, -70 (observed company center); 8 soldiers; HOLD; destination 50, -70.",
            "Castle: minecraft:overworld at 99, 100; garrison 10; established holding.",
            "Bad: minecraft:overworld at 999999999999999, 10; 3 soldiers; HOLD.");
        var points=SpyPosition.legacy(legacy);
        require(points.size()==2&&points.get(0).x()==-12&&points.get(1).dimension().equals("minecraft:the_nether"),"Legacy troop coordinates not recovered accurately");
        var old=new SpyManager.Report(UUID.randomUUID(),"Old realm",SpyRules.Topic.POSITIONS,100,legacy).save();old.remove("positions");
        var root=new CompoundTag();var archive=new net.minecraft.nbt.ListTag();archive.add(old);root.put("reports",archive);
        require(SpyManager.Account.load(root).reports.get(0).positions().equals(points),"Old position reports did not migrate");
    }
    public static void main(String[] args){missions();packets();facts();positions();System.out.println("Spy audit passed: purchase gates, due-time collection, restart persistence, private archives, refunds, retention, actual report facts, observed coordinates, legacy reports and packet round trips");}
}
