package com.bannerclaim;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client-side, non-destructive A/B benchmark. Uses existing world/army workload.
 * Collects render-frame intervals (not GPU time) and independent server tick telemetry.
 * All render configuration is restored on completion/cancellation/disconnect.
 */
final class RegimentBenchmarkRunner {
    private RegimentBenchmarkRunner() {}
    // Zero means retain the user's saved tier/category setting for that stage.
    // The last stage explicitly tests regiment-only local LOD without streaming
    // extra remote/virtual geometry, so baseline overhead is visible.
    // switches: -1 = user's saved state, 0 = disabled, 1 = enabled.
    // streamMode: 0 = saved, 1 = remote only, 2 = virtual only, 3 = local only, 4 = both forced on.
    private record Plan(String name,boolean lod,int physical,int remote,int virtual,
        int nearPx,int middlePx,int farPx,int streamMode,int fov,int grouping) {}
    private record Result(String name,boolean lod,int physical,int remote,int virtual,int nearPx,int middlePx,int farPx,
        boolean remoteEnabled,boolean virtualEnabled,boolean fovEnabled,boolean farGroupEnabled,
        int frames,double fps,double avgFrameMs,double p95FrameMs,double p99FrameMs,
        int serverProbes,double serverAvgMs,double serverP95Ms,double serverMaxMs,
        int loadedEntities,int loadedMobs,double lodRenderMs,double lodCaptureMs,
        double driftBlocks,double aiMsPerTick,double patrolMsPerTick,double kingdomMsPerTick,
        double rosterMsPerTick,int registeredRegimentMembers,int loadedRegimentMembers,int remoteSnapshotCount,int virtualSnapshotCount,
        int drawnDistantSprites,int drawnRemoteSprites,int drawnVirtualSprites,int fovRejected,
        int groupedRemoteSaved,int groupedVirtualSaved,String workloadClass,String renderStats,String notes) {}
    private record Settings(boolean lod,int physical,int remote,int virtual,int nearPx,int middlePx,int farPx,
        boolean remoteEnabled,boolean virtualEnabled,boolean fovEnabled,boolean farGroupEnabled,
        boolean backgroundCapture,boolean manualCapture,boolean profiler) {}
    private static final List<Plan> PLANS=List.of(
        new Plan("LOD OFF (3D baseline)",false,0,0,0,0,0,0,3,-1,-1),
        new Plan("LOD ON (saved settings)",true,0,0,0,0,0,0,0,-1,-1),
        new Plan("LOD ON 16px all distances",true,128,128,128,16,16,16,0,-1,-1),
        new Plan("LOD ON 32px all distances",true,128,128,128,32,32,32,0,-1,-1),
        new Plan("LOD ON 64px all distances",true,128,128,128,64,64,64,0,-1,-1),
        new Plan("LOD ON 128px all distances",true,128,128,128,128,128,128,0,-1,-1),
        new Plan("LOD ON adaptive 128/64/32px",true,128,128,128,128,64,32,0,-1,-1),
        new Plan("LOD ON local regiments only",true,0,0,0,0,0,0,3,-1,-1),
        new Plan("Distant FOV ON",true,0,0,0,0,0,0,4,1,-1),
        new Plan("Distant FOV OFF",true,0,0,0,0,0,0,4,0,-1),
        new Plan("Far grouping ON",true,0,0,0,0,0,0,4,-1,1),
        new Plan("Far grouping OFF",true,0,0,0,0,0,0,4,-1,0),
        new Plan("Remote physical stream only",true,0,0,0,0,0,0,1,-1,-1),
        new Plan("Virtual formations only",true,0,0,0,0,0,0,2,-1,-1)
    );
    private static final List<Result> RESULTS=new ArrayList<>();
    private static final List<Double> FRAME_MS=new ArrayList<>();
    private static final List<Double> SERVER_AVG=new ArrayList<>();
    private static final List<Double> SERVER_P95=new ArrayList<>();
    private static final List<Double> SERVER_MAX=new ArrayList<>();
    private static final List<Double> LOD_RENDER_MS=new ArrayList<>();
    private static final List<Double> LOD_CAPTURE_MS=new ArrayList<>();
    private static RegimentBenchmarkSamplePayload firstProbe,lastProbe;
    private static Settings saved;
    private static boolean running,quick, sampling;
    private static int step,requestId;
    private static long phaseStart,lastFrame,lastProbeSentNanos;
    private static double startX,startY,startZ,maxDrift,stageDrift;
    private static int referenceMobCount=-1;
    private static int referenceRegimentCount=-1;
    private static String initialWorkload="unknown";
    private static String worldName="unknown", dimension="unknown";
    private static Path lastReport;
    private static String status="Not running";

    static boolean running(){return running;}
    static String status(){return status;}
    static String lastReport(){return lastReport==null?"None":lastReport.toString();}
    static int completedStages(){return RESULTS.size();}
    static int totalStages(){return PLANS.size();}
    static String sceneStatus(){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return "Join a world to inspect the benchmark workload";
        int mobs=0,physical=0;
        for(net.minecraft.world.entity.Entity e:mc.level.entitiesForRendering()){
            if(e instanceof net.minecraft.world.entity.Mob)mobs++;
            if(RegimentRenderLOD.benchmarkHasMember(e.getUUID()))physical++;
        }
        return "Scene: "+physical+" loaded/"+RegimentRenderLOD.benchmarkRegisteredMembers()+" registered regiment members, "+mobs+" mobs, "+
            RegimentRenderLOD.benchmarkRemoteSnapshots()+" remote / "+RegimentRenderLOD.benchmarkVirtualSnapshots()+" virtual snapshots";
    }
    private static String classify(int loaded,int drawn){
        if(loaded>=100 && drawn>0)return "mixed_physical_and_distant";
        if(loaded>=100)return "physical_regiments";
        if(loaded>0)return "low_physical_regiment_count";
        if(drawn>0)return "distant_only_no_physical_regiments";
        return "no_confirmed_regiment_workload";
    }

    private static boolean hasLoadedRegiments(){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return false;
        for(net.minecraft.world.entity.Entity e:mc.level.entitiesForRendering())
            if(RegimentRenderLOD.benchmarkHasMember(e.getUUID()))return true;
        return false;
    }
    static void start(boolean quickMode){
        if(running)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null){status="Join a world before benchmarking";return;}
        if(RegimentRenderLOD.registryCapturing()){
            status="Stop the full mob sprite capture before benchmarking";return;
        }
        RegimentRenderLOD.loadSettings();
        saved=new Settings(RegimentRenderLOD.enabled,RegimentRenderLOD.physicalResolution,
            RegimentRenderLOD.remoteResolution,RegimentRenderLOD.virtualResolution,
            RegimentRenderLOD.distanceNearResolution,RegimentRenderLOD.distanceMidResolution,
            RegimentRenderLOD.distanceFarResolution,
            RegimentRenderLOD.distantSpritesEnabled,RegimentRenderLOD.virtualRegimentsEnabled,
            RegimentRenderLOD.frontFovOnly,RegimentRenderLOD.farGroupEnabled,
            RegimentRenderLOD.autoCaptureRoster,RegimentRenderLOD.capturingSession(),RegimentLODProfiler.enabled);
        quick=quickMode;running=true;RESULTS.clear();step=0;
        worldName=mc.getSingleplayerServer()!=null?"integrated server":"multiplayer server";
        dimension=mc.level.dimension().location().toString();
        startX=mc.player.getX();startY=mc.player.getY();startZ=mc.player.getZ();maxDrift=0;referenceMobCount=-1;referenceRegimentCount=-1;
        initialWorkload=sceneStatus();
        RegimentLODProfiler.enabled=true;
        // Benchmarks compare rendering configurations, not expensive GPU readbacks.
        // Preserve and restore capture mode even if the benchmark is cancelled.
        RegimentRenderLOD.autoCaptureRoster=false;
        RegimentRenderLOD.setCaptureSession(false);
        mc.setScreen(null); // keep benchmark free of GUI frame-time effects
        setPlan(PLANS.get(0));
        announce("Benchmark started: "+(quick?"Quick":"Full")+"; stay in the same location. No units will be spawned.");
        announce(initialWorkload);
        if(!hasLoadedRegiments())
            announce("WARNING: No physical regiment members tracked. This tests distant sprites, NOT the 2,000-soldier 3D/LOD comparison.");
    }
    static void cancel(){if(running)finish(true);}

    private static void setPlan(Plan plan){
        RegimentRenderLOD.enabled=plan.lod();
        if(plan.physical()>0){
            RegimentRenderLOD.setTierResolution(0,plan.physical());
            RegimentRenderLOD.setTierResolution(1,plan.remote());
            RegimentRenderLOD.setTierResolution(2,plan.virtual());
        }else if(saved!=null){
            RegimentRenderLOD.setTierResolution(0,saved.physical());
            RegimentRenderLOD.setTierResolution(1,saved.remote());
            RegimentRenderLOD.setTierResolution(2,saved.virtual());
        }
        RegimentRenderLOD.distanceNearResolution=plan.nearPx()==0?saved.nearPx():plan.nearPx();
        RegimentRenderLOD.distanceMidResolution=plan.middlePx()==0?saved.middlePx():plan.middlePx();
        RegimentRenderLOD.distanceFarResolution=plan.farPx()==0?saved.farPx():plan.farPx();
        RegimentRenderLOD.distantSpritesEnabled=switch(plan.streamMode()){
            case 1,4 -> true; case 2,3 -> false; default -> saved.remoteEnabled();
        };
        RegimentRenderLOD.virtualRegimentsEnabled=switch(plan.streamMode()){
            case 2,4 -> true; case 1,3 -> false; default -> saved.virtualEnabled();
        };
        RegimentRenderLOD.frontFovOnly=plan.fov()<0?saved.fovEnabled():plan.fov()==1;
        RegimentRenderLOD.farGroupEnabled=plan.grouping()<0?saved.farGroupEnabled():plan.grouping()==1;
        RegimentRenderLOD.resetTransitionStates();
        FRAME_MS.clear();SERVER_AVG.clear();SERVER_P95.clear();SERVER_MAX.clear();
        LOD_RENDER_MS.clear();LOD_CAPTURE_MS.clear();RegimentLODProfiler.reset();firstProbe=null;lastProbe=null;
        lastFrame=0;lastProbeSentNanos=0;stageDrift=0;phaseStart=System.nanoTime();sampling=false;requestId++;
        status="Stage "+(step+1)+"/"+PLANS.size()+": "+plan.name()+" (warm-up)";
        announce(status);
    }
    private static int warmupSeconds(){return quick?4:10;}
    private static int measureSeconds(){return quick?10:25;}
    static void tick(){
        if(!running)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || !dimension.equals(mc.level.dimension().location().toString())){
            finish(true);return;
        }
        double dx=mc.player.getX()-startX,dy=mc.player.getY()-startY,dz=mc.player.getZ()-startZ;
        maxDrift=Math.max(maxDrift,Math.sqrt(dx*dx+dy*dy+dz*dz));
        stageDrift=Math.max(stageDrift,Math.sqrt(dx*dx+dy*dy+dz*dz));
        long now=System.nanoTime();
        long elapsed=now-phaseStart;
        if(!sampling && elapsed>=warmupSeconds()*1_000_000_000L){
            sampling=true;phaseStart=now;lastFrame=0;lastProbeSentNanos=0;
            FRAME_MS.clear();SERVER_AVG.clear();SERVER_P95.clear();SERVER_MAX.clear();
        LOD_RENDER_MS.clear();LOD_CAPTURE_MS.clear();RegimentLODProfiler.reset();firstProbe=null;lastProbe=null;
            status="Stage "+(step+1)+"/"+PLANS.size()+": "+PLANS.get(step).name()+" (measuring)";
            announce(status);
        }
        if(!sampling)return;
        if(now-lastProbeSentNanos>=1_000_000_000L){
            lastProbeSentNanos=now;
            LOD_RENDER_MS.add(RegimentLODProfiler.renderMillis());
            LOD_CAPTURE_MS.add(RegimentLODProfiler.captureMillis());
            PacketDistributor.sendToServer(new RegimentBenchmarkProbePayload(requestId));
        }
        if(now-phaseStart>=measureSeconds()*1_000_000_000L){
            record();step++;
            if(step>=PLANS.size())finish(false);
            else setPlan(PLANS.get(step));
        }
    }
    /** Called once in normal AFTER_ENTITIES render pass, even with LODs disabled. */
    static void frame(){
        if(!running || !sampling)return;
        long now=System.nanoTime();
        if(lastFrame!=0){
            double ms=(now-lastFrame)/1_000_000.0;
            if(ms>0.01 && ms<1000.0)FRAME_MS.add(ms);
        }
        lastFrame=now;
    }
    static void receive(RegimentBenchmarkSamplePayload payload){
        if(!running || !sampling || payload.requestId()!=requestId || payload.samples()<10)return;
        SERVER_AVG.add((double)payload.averageMs());
        SERVER_P95.add((double)payload.p95Ms());
        SERVER_MAX.add((double)payload.maxMs());
        if(firstProbe==null)firstProbe=payload;
        lastProbe=payload;
    }
    private static double average(List<Double> a){
        if(a.isEmpty())return Double.NaN;
        double sum=0;for(double v:a)sum+=v;return sum/a.size();
    }
    private static double percentile(List<Double> a,double p){
        if(a.isEmpty())return Double.NaN;
        List<Double> sorted=new ArrayList<>(a);Collections.sort(sorted);
        return sorted.get(Math.min(sorted.size()-1,Math.max(0,(int)Math.ceil(sorted.size()*p)-1)));
    }
    private static void record(){
        Plan plan=PLANS.get(step);
        double frameAvg=average(FRAME_MS);
        String notes=FRAME_MS.size()<10?"too few rendered frames":"";
        if(stageDrift>4)notes+=(notes.isEmpty()?"":"; ")+"player moved >4 blocks";
        if(SERVER_AVG.isEmpty())notes+=(notes.isEmpty()?"":"; ")+"no server telemetry";
        int entityCount=0,mobCount=0,loadedRegimentMembers=0;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level!=null){
            for(net.minecraft.world.entity.Entity entity:mc.level.entitiesForRendering()){
                entityCount++;
                if(entity instanceof net.minecraft.world.entity.Mob)mobCount++;
                if(RegimentRenderLOD.benchmarkHasMember(entity.getUUID()))loadedRegimentMembers++;
            }
        }
        int tracked=RegimentRenderLOD.benchmarkRegisteredMembers();
        int remote=RegimentRenderLOD.benchmarkRemoteSnapshots();
        int virtual=RegimentRenderLOD.benchmarkVirtualSnapshots();
        int drawn=RegimentRenderLOD.benchmarkDrawnDistantSprites();
        if(referenceRegimentCount<0)referenceRegimentCount=tracked;
        else if(Math.abs(tracked-referenceRegimentCount)>Math.max(10,referenceRegimentCount/10))
            notes+=(notes.isEmpty()?"":"; ")+"tracked regiment count differs from baseline by >10%";
        if(plan.grouping()==1 && RegentNonzeroGroupingWarning()){
            notes+=(notes.isEmpty()?"":"; ")+"no far regiments grouped: grouping comparison may have no applicable workload";
        }
        if(loadedRegimentMembers==0)
            notes+=(notes.isEmpty()?"":"; ")+"NO LOADED PHYSICAL REGIMENTS: LOD off/on is not a 3D-vs-sprite regiment A/B test";
        else if(loadedRegimentMembers<100)
            notes+=(notes.isEmpty()?"":"; ")+"too few tracked physical regiment soldiers for a 2,000-soldier stress test";
        if(referenceMobCount<0)referenceMobCount=mobCount;
        else if(Math.abs(mobCount-referenceMobCount)>Math.max(10,referenceMobCount/10))
            notes+=(notes.isEmpty()?"":"; ")+"loaded mob count differs from baseline by >10%";
        RESULTS.add(new Result(plan.name(),plan.lod(),
            RegimentRenderLOD.physicalResolution,RegimentRenderLOD.remoteResolution,RegimentRenderLOD.virtualResolution,
            RegimentRenderLOD.distanceNearResolution,RegimentRenderLOD.distanceMidResolution,
            RegimentRenderLOD.distanceFarResolution,
            RegimentRenderLOD.distantSpritesEnabled,RegimentRenderLOD.virtualRegimentsEnabled,
            RegimentRenderLOD.frontFovOnly,RegimentRenderLOD.farGroupEnabled,
            FRAME_MS.size(),Double.isNaN(frameAvg)?Double.NaN:1000.0/frameAvg,
            frameAvg,percentile(FRAME_MS,.95),percentile(FRAME_MS,.99),SERVER_AVG.size(),
            average(SERVER_AVG),average(SERVER_P95),SERVER_MAX.stream().mapToDouble(Double::doubleValue).max().orElse(Double.NaN),
            entityCount,mobCount,average(LOD_RENDER_MS),average(LOD_CAPTURE_MS),stageDrift,perTick(0),perTick(1),perTick(2),perTick(3),tracked,loadedRegimentMembers,remote,virtual,drawn,
            RegimentRenderLOD.benchmarkRemoteDraws(),RegimentRenderLOD.benchmarkVirtualDraws(),
            RegimentRenderLOD.benchmarkFovRejected(),RegimentRenderLOD.benchmarkRemoteSpritesSaved(),
            RegimentRenderLOD.benchmarkVirtualSpritesSaved(),classify(loadedRegimentMembers,drawn),RegimentRenderLOD.stats(),notes));
    }
    private static boolean RegentNonzeroGroupingWarning(){
        return RegimentRenderLOD.benchmarkRemoteSpritesSaved()+RegimentRenderLOD.benchmarkVirtualSpritesSaved()==0;
    }
    private static double perTick(int kind){
        if(firstProbe==null || lastProbe==null)return Double.NaN;
        long ticks=lastProbe.tickSequence()-firstProbe.tickSequence();
        if(ticks<=0)return Double.NaN;
        long nanos=switch(kind){
            case 0 -> lastProbe.aiNanos()-firstProbe.aiNanos();
            case 1 -> lastProbe.patrolNanos()-firstProbe.patrolNanos();
            case 2 -> lastProbe.kingdomNanos()-firstProbe.kingdomNanos();
            default -> lastProbe.rosterNanos()-firstProbe.rosterNanos();
        };
        return Math.max(0,nanos)/(ticks*1_000_000.0);
    }
    private static void restore(){
        if(saved==null)return;
        RegimentRenderLOD.enabled=saved.lod();
        RegimentRenderLOD.setTierResolution(0,saved.physical());
        RegimentRenderLOD.setTierResolution(1,saved.remote());
        RegimentRenderLOD.setTierResolution(2,saved.virtual());
        RegimentRenderLOD.distanceNearResolution=saved.nearPx();
        RegimentRenderLOD.distanceMidResolution=saved.middlePx();
        RegimentRenderLOD.distanceFarResolution=saved.farPx();
        RegimentRenderLOD.distantSpritesEnabled=saved.remoteEnabled();
        RegimentRenderLOD.virtualRegimentsEnabled=saved.virtualEnabled();
        RegimentRenderLOD.frontFovOnly=saved.fovEnabled();
        RegimentRenderLOD.farGroupEnabled=saved.farGroupEnabled();
        RegimentRenderLOD.autoCaptureRoster=saved.backgroundCapture();
        RegimentRenderLOD.setCaptureSession(saved.manualCapture());
        RegimentLODProfiler.enabled=saved.profiler();
        RegimentRenderLOD.resetTransitionStates();
    }
    private static void finish(boolean cancelled){
        if(!running)return;
        running=false;
        restore();
        status=cancelled?"Benchmark stopped; partial results saved":"Benchmark complete";
        try{lastReport=export(cancelled);announce(status+". Report: "+lastReport);}
        catch(IOException e){BannerClaim.LOGGER.error("Could not export LOD benchmark",e);announce("Benchmark export failed: "+e.getMessage());}
    }
    private static void announce(String message){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null)mc.player.displayClientMessage(Component.literal("[Banner Benchmark] "+message),false);
    }
    private static String csv(double v){return Double.isFinite(v)?String.format(Locale.ROOT,"%.3f",v):"";}
    private static String quote(String s){return "\""+s.replace("\"","\"\"").replace("\r"," ").replace("\n"," ")+"\"";}
    private static byte[] csvReport(){
        StringBuilder b=new StringBuilder("stage,lod,physical_cap_px,remote_cap_px,virtual_cap_px,near_px,middle_px,far_px,remote_enabled,virtual_enabled,fov_enabled,far_grouping_enabled,frames,fps,avg_frame_ms,p95_frame_ms,p99_frame_ms,server_probes,server_avg_ms,server_p95_ms,server_max_ms,loaded_entities,loaded_mobs,lod_render_cpu_ms,lod_capture_cpu_ms,drift_blocks,regiment_ai_ms_per_tick,patrols_ms_per_tick,kingdoms_ms_per_tick,roster_sync_ms_per_tick,registered_regiment_members,loaded_regiment_members,remote_snapshots,virtual_snapshots,drawn_distant_sprites,drawn_remote_sprites,drawn_virtual_sprites,fov_rejected,remote_grouping_saved,virtual_grouping_saved,workload_class,lod_counts,notes\n");
        for(Result r:RESULTS){
            b.append(quote(r.name())).append(',').append(r.lod()).append(',').append(r.physical()).append(',').append(r.remote()).append(',').append(r.virtual()).append(',').append(r.nearPx()).append(',').append(r.middlePx()).append(',').append(r.farPx()).append(',').append(r.remoteEnabled()).append(',').append(r.virtualEnabled()).append(',').append(r.fovEnabled()).append(',').append(r.farGroupEnabled()).append(',').append(r.frames()).append(',')
                .append(csv(r.fps())).append(',').append(csv(r.avgFrameMs())).append(',').append(csv(r.p95FrameMs())).append(',').append(csv(r.p99FrameMs())).append(',')
                .append(r.serverProbes()).append(',').append(csv(r.serverAvgMs())).append(',').append(csv(r.serverP95Ms())).append(',').append(csv(r.serverMaxMs())).append(',').append(r.loadedEntities()).append(',').append(r.loadedMobs()).append(',').append(csv(r.lodRenderMs())).append(',').append(csv(r.lodCaptureMs())).append(',')
                .append(csv(r.driftBlocks())).append(',').append(csv(r.aiMsPerTick())).append(',').append(csv(r.patrolMsPerTick())).append(',').append(csv(r.kingdomMsPerTick())).append(',').append(csv(r.rosterMsPerTick())).append(',').append(r.registeredRegimentMembers()).append(',').append(r.loadedRegimentMembers()).append(',').append(r.remoteSnapshotCount()).append(',').append(r.virtualSnapshotCount()).append(',').append(r.drawnDistantSprites()).append(',').append(r.drawnRemoteSprites()).append(',').append(r.drawnVirtualSprites()).append(',').append(r.fovRejected()).append(',').append(r.groupedRemoteSaved()).append(',').append(r.groupedVirtualSaved()).append(',').append(quote(r.workloadClass())).append(',').append(quote(r.renderStats())).append(',').append(quote(r.notes())).append('\n');
        }
        return b.toString().getBytes(StandardCharsets.UTF_8);
    }
    private static JsonObject reportJson(boolean cancelled){
        JsonObject root=new JsonObject();root.addProperty("schema","bannerclaim-regiment-benchmark-v3");
        root.addProperty("profiler_revision","phase6-cache-first-fov-group-isolation");
        root.addProperty("cancelled",cancelled);root.addProperty("world_type",worldName);
        root.addProperty("dimension",dimension);root.addProperty("quick",quick);
        root.addProperty("warmup_seconds",warmupSeconds());root.addProperty("measurement_seconds",measureSeconds());
        root.addProperty("camera_start_x",startX);root.addProperty("camera_start_y",startY);root.addProperty("camera_start_z",startZ);
        root.addProperty("max_player_drift_blocks",maxDrift);
        root.addProperty("initial_workload",initialWorkload);
        root.addProperty("physical_regiment_ab_valid",!RESULTS.isEmpty() &&
            RESULTS.stream().allMatch(r->r.loadedRegimentMembers()>=100));
        root.addProperty("validity_guidance", "At least 100 CLIENT-LOADED physical regiment members are required for basic physical A/B validity; test 2000+ for the intended stress scenario. Distant-only results are still useful for remote sprite overhead.");
        root.addProperty("server_timing","Pre-to-Post ServerTickEvent wall-clock, 20-tick rolling window; not CPU utilization or packet latency");
        root.addProperty("server_subsystems","Per-tick wall-clock cost of BannerAI controller, patrol manager, NPC kingdoms, and regiment roster sync; averages across probe ticks");
        root.addProperty("frame_timing","AFTER_ENTITIES render stage frame intervals, not GPU timing");
        root.addProperty("minecraft_version",Minecraft.getInstance().getLaunchedVersion());
        root.addProperty("iris_installed",net.neoforged.fml.ModList.get().isLoaded("iris"));
        root.addProperty("sodium_installed",net.neoforged.fml.ModList.get().isLoaded("sodium"));
        root.addProperty("voxy_installed",net.neoforged.fml.ModList.get().isLoaded("voxy"));
        root.addProperty("ferritecore_installed",net.neoforged.fml.ModList.get().isLoaded("ferritecore"));
        root.addProperty("shader_pack_name","Not detected by benchmark; write shader name in your upload message");
        root.addProperty("counter_sampling","Distant draw, FOV reject and grouped-saved counters are from the last recorded render pass of each stage, not averages.");
        root.addProperty("capture_policy","Automatic and manual sprite capture disabled during benchmark; restored on finish.");
        root.addProperty("test_method","Existing nearby army only. No mobs spawned; client switches rendering settings; server workload not artificially controlled.");
        JsonArray rows=new JsonArray();
        for(Result r:RESULTS){
            JsonObject o=new JsonObject();o.addProperty("stage",r.name());o.addProperty("lod",r.lod());
            o.addProperty("physical_px",r.physical());o.addProperty("remote_px",r.remote());o.addProperty("virtual_px",r.virtual());
            o.addProperty("near_px",r.nearPx());o.addProperty("middle_px",r.middlePx());o.addProperty("far_px",r.farPx());
            o.addProperty("remote_enabled",r.remoteEnabled());o.addProperty("virtual_enabled",r.virtualEnabled());
            o.addProperty("fov_enabled",r.fovEnabled());o.addProperty("far_grouping_enabled",r.farGroupEnabled());
            o.addProperty("client_frames",r.frames());
            addFinite(o,"fps",r.fps());addFinite(o,"avg_frame_ms",r.avgFrameMs());
            addFinite(o,"p95_frame_ms",r.p95FrameMs());addFinite(o,"p99_frame_ms",r.p99FrameMs());
            o.addProperty("server_probes",r.serverProbes());addFinite(o,"server_avg_ms",r.serverAvgMs());
            addFinite(o,"server_p95_ms",r.serverP95Ms());addFinite(o,"server_max_ms",r.serverMaxMs());
            o.addProperty("loaded_entities",r.loadedEntities());o.addProperty("loaded_mobs",r.loadedMobs());
            addFinite(o,"lod_render_cpu_ms",r.lodRenderMs());addFinite(o,"lod_capture_cpu_ms",r.lodCaptureMs());
            addFinite(o,"player_drift_blocks",r.driftBlocks());
            addFinite(o,"regiment_ai_ms_per_tick",r.aiMsPerTick());
            addFinite(o,"patrols_ms_per_tick",r.patrolMsPerTick());
            addFinite(o,"kingdoms_ms_per_tick",r.kingdomMsPerTick());
            addFinite(o,"roster_sync_ms_per_tick",r.rosterMsPerTick());o.addProperty("registered_regiment_members",r.registeredRegimentMembers());
            o.addProperty("loaded_regiment_members",r.loadedRegimentMembers());
            o.addProperty("remote_snapshots",r.remoteSnapshotCount());
            o.addProperty("virtual_snapshots",r.virtualSnapshotCount());
            o.addProperty("drawn_distant_sprites",r.drawnDistantSprites());
            o.addProperty("drawn_remote_sprites",r.drawnRemoteSprites());
            o.addProperty("drawn_virtual_sprites",r.drawnVirtualSprites());
            o.addProperty("fov_rejected",r.fovRejected());
            o.addProperty("remote_grouping_saved",r.groupedRemoteSaved());
            o.addProperty("virtual_grouping_saved",r.groupedVirtualSaved());
            o.addProperty("workload_class",r.workloadClass());
            o.addProperty("lod_counts",r.renderStats());o.addProperty("notes",r.notes());rows.add(o);
        }
        root.add("stages",rows);return root;
    }
    private static byte[] workloadSummary(){
        StringBuilder s=new StringBuilder("Realmforge workload validation (Phase 6)\n\n");
        s.append("Initial scene: ").append(initialWorkload).append("\n");
        boolean valid=!RESULTS.isEmpty() && RESULTS.stream().allMatch(r->r.loadedRegimentMembers()>=100);
        s.append("Physical regiment A/B valid: ").append(valid).append("\n");
        if(!valid)s.append("WARNING: The result is NOT a physical regiment LOD stress comparison.\n")
            .append("For a meaningful army benchmark, stand near a loaded 2,000-soldier physical regiment and rerun.\n");
        s.append("Server MSPT is derived from rolling 20-tick summaries, sampled about once per second. ")
            .append("It is not a full tick-trace or a GPU measurement.\n\n");
        for(Result r:RESULTS)s.append(r.name()).append(": ").append(r.workloadClass())
            .append(", loaded members=").append(r.loadedRegimentMembers())
            .append(" / registered=").append(r.registeredRegimentMembers())
            .append(", distant drawn=").append(r.drawnDistantSprites())
            .append(", FPS=").append(csv(r.fps())).append("\n");
        return s.toString().getBytes(StandardCharsets.UTF_8);
    }
    private static void addFinite(JsonObject o,String k,double v){if(Double.isFinite(v))o.addProperty(k,v);}
    private static void put(ZipOutputStream z,String name,byte[] content)throws IOException{
        z.putNextEntry(new ZipEntry(name));z.write(content);z.closeEntry();
    }
    private static Path export(boolean cancelled)throws IOException{
        Path directory=FMLPaths.GAMEDIR.get().resolve("bannerclaim-benchmarks");
        Files.createDirectories(directory);
        String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        Path dest=directory.resolve("bannerclaim-benchmark-"+stamp+".zip");
        try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(dest))){
            put(z,"stages.csv",csvReport());
            put(z,"workload_validation.txt",workloadSummary());
            put(z,"report.json",new GsonBuilder().setPrettyPrinting().create().toJson(reportJson(cancelled)).getBytes(StandardCharsets.UTF_8));
            put(z,"README.txt",("Realmforge benchmark export\n\n"+
                "Please upload this ZIP to ChatGPT for the next performance optimization update.\n"+
                "Compare FPS/frame time and server MSPT separately. This benchmark does not spawn artificial load.\n"+
                "FPS is based on client frame intervals; server ms is tick wall-clock, not CPU percentage.\n"+
                "Remote/virtual snapshot toggles change network work, but not regiment AI semantics.\n"+
                "FOV and grouping stages force both distant streams on to isolate those optimizations.\n"+
                "Per-stage FOV/group/draw counters are last-frame values, not stage averages.\n"+
                "IMPORTANT: check workload_validation.txt; remote-only LOD tests are not equivalent to 3D regiment stress tests.\n"+
                "For best comparisons: keep camera fixed and use the same nearby soldier workload.\n").getBytes(StandardCharsets.UTF_8));
        }
        return dest;
    }
}
