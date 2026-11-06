package com.bannerclaim;

import java.util.Arrays;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Rolling server tick wall-clock sampler. No entity scanning and no persistence. */
public final class RegimentBenchmarkServer {
    private RegimentBenchmarkServer() {}
    private static final int WINDOW=20;
    private static final long[] TICKS=new long[WINDOW];
    private static int count,head;
    private static long started;
    private static Object lastServer;
    private static long tickSequence, aiNanos, patrolNanos, kingdomNanos, rosterNanos;
    // Cumulative timings avoid sampling artifacts when multiple players request reports.
    static long beginTask(){return System.nanoTime();}
    static void finishTask(String task,long started){
        long elapsed=Math.max(0,System.nanoTime()-started);
        switch(task){
            case "ai" -> aiNanos+=elapsed;
            case "patrol" -> patrolNanos+=elapsed;
            case "kingdom" -> kingdomNanos+=elapsed;
            case "roster" -> rosterNanos+=elapsed;
            default -> { }
        }
    }

    @SubscribeEvent public static void pre(ServerTickEvent.Pre event){
        if(lastServer!=event.getServer()){
            lastServer=event.getServer();count=0;head=0;tickSequence=0;aiNanos=0;patrolNanos=0;kingdomNanos=0;rosterNanos=0;
        }
        started=System.nanoTime();
    }
    @SubscribeEvent public static void post(ServerTickEvent.Post event){
        long elapsed=System.nanoTime()-started;
        if(started>0 && elapsed>=0){tickSequence++;TICKS[head]=elapsed;head=(head+1)%WINDOW;if(count<WINDOW)count++;}
    }
    public static void reply(ServerPlayer player,RegimentBenchmarkProbePayload request){
        if(count==0){PacketDistributor.sendToPlayer(player,new RegimentBenchmarkSamplePayload(request.requestId(),0,0,0,0,tickSequence,aiNanos,patrolNanos,kingdomNanos,rosterNanos));return;}
        long[] sorted=Arrays.copyOf(TICKS,count);
        Arrays.sort(sorted);
        double sum=0;
        for(long value:sorted)sum+=value;
        PacketDistributor.sendToPlayer(player,new RegimentBenchmarkSamplePayload(request.requestId(),count,
            (float)(sum/count/1_000_000.0),
            (float)(sorted[Math.min(count-1,(int)Math.ceil(count*.95)-1)]/1_000_000.0),
            (float)(sorted[count-1]/1_000_000.0),tickSequence,aiNanos,patrolNanos,kingdomNanos,rosterNanos));
    }
}
