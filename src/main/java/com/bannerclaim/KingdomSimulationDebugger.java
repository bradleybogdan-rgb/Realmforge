package com.bannerclaim;

import com.google.gson.Gson;
import net.minecraft.server.MinecraftServer;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

/** Server-side, administrator-triggered trace of the actual virtual NPC state. */
final class KingdomSimulationDebugger {
    private static final Gson JSON=new Gson();
    enum RecordingLevel {STANDARD, DETAILED, DIAGNOSTIC}
    private static RecordingLevel recordingLevel=RecordingLevel.STANDARD;
    static String cycleRecordingLevel(){
        recordingLevel=RecordingLevel.values()[(recordingLevel.ordinal()+1)%RecordingLevel.values().length];
        return "Simulation recording level: "+recordingLevel+
            " (Standard: strategic/cycle, Detailed: decisions, Diagnostic: every movement and combat round)";
    }
    static String recordingLevel(){return recordingLevel.name();}
    private static final ThreadMXBean CPU=ManagementFactory.getThreadMXBean();
    private static final Map<String,Metric> METRICS=new LinkedHashMap<>();
    private static final Map<UUID,Long> TARGET_AUDIT_CYCLES=new HashMap<>();
    private static long startedNanos, startedCpuNanos, startedEpochMillis, startedVirtualTick, measuredLogNanos;
    private static boolean finalizingRun;
    private static int requestedCycles;
    private static boolean automatedRun;
    private static final class Metric {
        long count,total,max;
        final long[] bucket=new long[8];
        void add(long ns){count++;total+=ns;max=Math.max(max,ns);int i=0;long bound=250_000L;while(i<7&&ns>bound){i++;bound*=2;}bucket[i]++;}
        Map<String,Object> asMap(){return data("count",count,"totalMs",total/1e6,"averageMs",count==0?0:total/1e6/count,"maxMs",max/1e6,"durationBuckets",bucket);}
    }
    static void measure(String name,long nanos){if(recording&&nanos>=0)METRICS.computeIfAbsent(name,k->new Metric()).add(nanos);}
    static boolean fullTargetAuditDue(MinecraftServer server,UUID kingdom){
        if(!recording)return false;
        long cycle=NpcKingdomManager.simulationNow(server)/36000L;
        if(Objects.equals(TARGET_AUDIT_CYCLES.get(kingdom),cycle))return false;
        TARGET_AUDIT_CYCLES.put(kingdom,cycle);
        return true;
    }
    static void beginRun(MinecraftServer server,int cycles){
        requestedCycles=cycles;automatedRun=true;
        startedNanos=System.nanoTime();startedEpochMillis=System.currentTimeMillis();
        startedVirtualTick=NpcKingdomManager.simulationNow(server);
        startedCpuNanos=CPU.isCurrentThreadCpuTimeSupported()?CPU.getCurrentThreadCpuTime():-1;
        event(server,"AUTOMATED_SIMULATION_START",data("requestedCycles",cycles,"unlimited",cycles==0,
            "recordingLevel",recordingLevel.name(),"wallStartEpochMs",startedEpochMillis));
    }
    static void endRun(MinecraftServer server,NpcKingdomManager.State state,String outcome,long cycles,long movementSteps){
        if(!recording)return;
        finalizingRun=true;
        long elapsed=Math.max(1,System.nanoTime()-startedNanos);
        long cpu=startedCpuNanos>=0?CPU.getCurrentThreadCpuTime()-startedCpuNanos:-1;
        event(server,"AUTOMATED_SIMULATION_END",data("outcome",outcome,"completedCycles",cycles,"requestedCycles",requestedCycles,"wallDurationMs",elapsed/1e6));
        snapshot(server,state,"SIMULATION_"+outcome);
        String snapshotIoError=null;
        try {
            if(snapshotWriter!=null)snapshotWriter.drain();
        }catch(RuntimeException failure){
            snapshotIoError=failure.toString();
            BannerClaim.LOGGER.error("Realmforge simulation snapshot IO failed",failure);
        }
        try{
            reconcileTreasuries(state);
            Map<String,Object> report=data("status",snapshotIoError==null?outcome:"FAILED_SNAPSHOT_IO","requestedCycles",requestedCycles,"completedCycles",cycles,
                "movementSteps",movementSteps,"startEpochMillis",startedEpochMillis,"elapsedRealSeconds",elapsed/1e9,
                "cyclesPerRealSecond",cycles*1e9/elapsed,"serverThreadCpuMs",cpu<0?null:cpu/1e6,
                "timelineEvents",serial,"recordingLevel",recordingLevel.name(),
                "decisionsExamined",decisions,"decisionsSuppressed",suppressedDecisions,
                "treasuryTransactions",treasuryTransactions,
                "kingdomsWithTargetAudits",TARGET_AUDIT_CYCLES.size(),
                "profilingNote","These wall-time measurements are instrumentation of Realmforge paths; thread CPU includes other work executed on the server thread. Client frame times are not captured.");
            Map<String,Object> sections=new LinkedHashMap<>();
            for(var entry:METRICS.entrySet())sections.put(entry.getKey(),entry.getValue().asMap());
            report.put("subsystems",sections);
            report.put("snapshotIo",snapshotWriter==null?Map.of("mode","unavailable"):snapshotWriter.stats());
            Files.writeString(folder.resolve("PERFORMANCE_REPORT.json"),JSON.toJson(report),StandardCharsets.UTF_8);
        }catch(IOException ex){BannerClaim.LOGGER.error("Could not write performance report",ex);}
        dump(server,state);close();automatedRun=false;finalizingRun=false;
    }
    private static boolean recording=false;
    private static Path folder;
    private static BufferedWriter events;
    private static BufferedWriter emeraldLedger;
    private static AsyncSnapshotWriter snapshotWriter;
    private static MinecraftServer activeServer;
    private static final Map<UUID,Integer> openingTreasuries=new HashMap<>();
    private static final Map<UUID,Long> treasuryDeltas=new HashMap<>();
    private static long treasuryTransactions=0;
    private static long serial=0;
    private static final Map<String,String> last=new HashMap<>();
    // Last states are compared before any per-entity JSON serialization. This
    // avoids parsing previous JSON on every virtual movement step.
    private record CompanyState(String dimension,int x,int z,int targetX,int targetZ,
                                String order,String objective,int home,int strength,
                                String composition,List<String> roster,boolean deployed,String assistAlly){}
    private record HoldingState(String name,String dimension,int x,int y,int z,
                                int garrison,int garrisonLevel,int reserve,int capacity,
                                int active,boolean claimed,int siegeProgress,boolean towerPlaced,String towerTemplate){}
    private static final Map<String,CompanyState> lastPatrol=new HashMap<>();
    private static final Map<String,HoldingState> lastHolding=new HashMap<>();
    private static final Map<String,List<String>> lastHistory=new HashMap<>();
    private static final Map<String,List<String>> lastEconomy=new HashMap<>();
    private static final Map<String,List<String>> lastMilitary=new HashMap<>();
    private static final Map<String,List<String>> lastPolitics=new HashMap<>();
    private static long snapshots=0, movements=0, changes=0, decisions=0, suppressedDecisions=0;
    private static final int DECISION_CACHE_LIMIT=12000;
    private static final Map<String,Integer> decisionCache=new HashMap<>();
    private KingdomSimulationDebugger(){}
    static boolean active(){return recording;}
    static void reset(){close();folder=null;activeServer=null;openingTreasuries.clear();treasuryDeltas.clear();treasuryTransactions=0;serial=0;last.clear();lastPatrol.clear();lastHolding.clear();lastHistory.clear();lastEconomy.clear();lastMilitary.clear();lastPolitics.clear();decisionCache.clear();TARGET_AUDIT_CYCLES.clear();METRICS.clear();automatedRun=false;startedNanos=0;measuredLogNanos=0;suppressedDecisions=0;snapshots=movements=changes=decisions=0;}
    private static Map<String,Object> data(Object... values){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)m.put((String)values[i],values[i+1]);return m;}
    /** Keep traces valid JSON without changing the AI's sentinel scores. */
    private static Object jsonSafe(Object value){
        if(value instanceof Double d && !Double.isFinite(d))
            return d.isNaN()?"NaN":d>0?"Infinity":"-Infinity";
        if(value instanceof Float f && !Float.isFinite(f))
            return f.isNaN()?"NaN":f>0?"Infinity":"-Infinity";
        if(value instanceof Map<?,?> map){
            Map<String,Object> safe=new LinkedHashMap<>();
            for(Map.Entry<?,?> entry:map.entrySet())
                safe.put(String.valueOf(entry.getKey()),jsonSafe(entry.getValue()));
            return safe;
        }
        if(value instanceof Iterable<?> iterable){
            List<Object> safe=new ArrayList<>();
            for(Object item:iterable)safe.add(jsonSafe(item));
            return safe;
        }
        if(value!=null&&value.getClass().isArray()){
            List<Object> safe=new ArrayList<>();
            for(int i=0;i<java.lang.reflect.Array.getLength(value);i++)
                safe.add(jsonSafe(java.lang.reflect.Array.get(value,i)));
            return safe;
        }
        return value;
    }
    private static void event(MinecraftServer server,String type,Map<String,Object> data){
        if(!recording||events==null)return;
        long started=System.nanoTime();
        try{Map<String,Object> line=new LinkedHashMap<>();line.put("seq",++serial);line.put("serverTick",server.getTickCount());line.put("worldTime",server.overworld().getGameTime());line.put("npcVirtualTime",NpcKingdomManager.simulationNow(server));line.put("type",type);line.putAll(data);events.write(JSON.toJson(jsonSafe(line)));events.newLine();}
        catch(IOException error){BannerClaim.LOGGER.error("Kingdom debugger recording stopped after write error",error);close();}
        finally{measure("LOGGER_EVENT_SERIALIZE_WRITE",System.nanoTime()-started);}
    }
    static void note(MinecraftServer server,String type,String message){event(server,type,data("message",message,"virtualTick",NpcKingdomManager.simulationNow(server)));}
    /** Capture evaluator inputs at decision time, including losing and ineligible options.
     * This deliberately records the evaluated facts rather than reconstructing reasons
     * from the next snapshot. Disabled recording has no serialization cost. */
    static void decision(MinecraftServer server,String phase,NpcKingdomManager.Kingdom kingdom,Object... facts){
        if(!recording)return;
        if(recordingLevel==RecordingLevel.STANDARD&&!(phase.startsWith("KINGDOM_FINANCIAL")
            ||phase.startsWith("NATIONAL_STRATEGY")||phase.startsWith("WAR_DECLARATION")
            ||phase.startsWith("FORMAL_TREATY")||phase.startsWith("PLAYER_ALLIANCE")||phase.startsWith("PROXY_WAR")||phase.startsWith("FOREIGN_POLICY_CANDIDATES")
            ||phase.startsWith("GARRISON_PORTFOLIO")||phase.startsWith("EXPANSION_INVESTMENT")
            ||phase.startsWith("OCCUPATION_DETACHMENT")||phase.startsWith("PURPOSE_DRIVEN")
            ||phase.startsWith("CONQUEST_OUTCOME")||phase.startsWith("FEUDAL_INTERNAL_")
            ||phase.startsWith("VASSAL_")||phase.startsWith("VASSALIZATION_")))return;
        long started=System.nanoTime();
        Map<String,Object> detail=data(facts);
        detail.put("kingdom",kingdom.name);
        detail.put("kingdomId",kingdom.kingdomId.toString());
        detail.put("phase",phase);
        decisions++;
        // Suppress an unchanged evaluation for the same kingdom/phase/target.
        // Every distinct transition remains recorded with its timestamp, while
        // repeated identical evaluations consume neither JSONL space nor IO.
        String subject=String.valueOf(detail.getOrDefault("target",
            detail.getOrDefault("defender",detail.getOrDefault("opponent",
                detail.getOrDefault("enemy",detail.getOrDefault("objective",""))))));
        // Audit subjects are per holding, not just per enemy. A holding that
        // changes its evaluation must not overwrite an unrelated holding's cache.
        if(detail.containsKey("hold"))subject+="|"+detail.get("hold")+"|"+
            detail.getOrDefault("dimension","")+"|"+detail.getOrDefault("x","")+"|"+detail.getOrDefault("z","");
        String cacheKey=kingdom.kingdomId+"|"+phase+"|"+subject;
        int signature=detail.hashCode();
        // Applied feudal outcomes and actual economic settlements are events,
        // not repeated hypothetical evaluations. Two identical consecutive
        // payments still happened twice and MUST each appear in the trace.
        boolean appliedEvent=phase.equals("VASSAL_TRIBUTE_SETTLEMENT")
            ||phase.equals("VASSAL_PROTECTION_CALL")
            ||phase.equals("VASSALIZATION_APPLIED");
        if(!appliedEvent&&Objects.equals(signature,decisionCache.get(cacheKey))){
            suppressedDecisions++;measure("LOGGER_DECISION_DEDUP",System.nanoTime()-started);return;
        }
        if(!appliedEvent){
            if(decisionCache.size()>DECISION_CACHE_LIMIT)decisionCache.clear();
            decisionCache.put(cacheKey,signature);
        }
        event(server,"DECISION_EVALUATION",detail);measure("LOGGER_DECISION_DEDUP",System.nanoTime()-started);
    }

    /** Exact NPC treasury mutation. Called at the assignment site, not from a
     * history string. Source tags reference the audited code path. */
    static int emeraldChange(NpcKingdomManager.Kingdom kingdom,int after,String source){
        if(!recording||emeraldLedger==null||activeServer==null)return after;
        int before=kingdom.treasury;
        if(before==after)return after;
        UUID id=kingdom.kingdomId;
        openingTreasuries.putIfAbsent(id,before);
        treasuryDeltas.merge(id,(long)after-before,Long::sum);
        treasuryTransactions++;
        Map<String,Object> data=data("sequence",treasuryTransactions,"kingdom",kingdom.name,
            "kingdomId",id.toString(),"cycle",NpcKingdomManager.simulationNow(activeServer)/36000L,
            "virtualTime",NpcKingdomManager.simulationNow(activeServer),
            "before",before,"after",after,"delta",after-before,"source",source);
        try{emeraldLedger.write(JSON.toJson(data));emeraldLedger.newLine();}
        catch(IOException error){BannerClaim.LOGGER.error("Treasury ledger write failed",error);close();}
        return after;
    }
    /** Every captured mutation must reconcile exactly, including transfers,
     * administrative upkeep, war loot and explicit admin intervention. */
    private static void reconcileTreasuries(NpcKingdomManager.State state){
        if(folder==null)return;
        Map<String,Object> rows=new LinkedHashMap<>();
        for(NpcKingdomManager.Kingdom k:state.kingdoms.values()){
            int start=openingTreasuries.getOrDefault(k.kingdomId,k.treasury);
            long change=treasuryDeltas.getOrDefault(k.kingdomId,0L);
            rows.put(k.name,data("starting",start,"recordedDelta",change,"expected",start+change,
                "actual",k.treasury,"unexplained",(long)k.treasury-start-change));
        }
        try{Files.writeString(folder.resolve("TREASURY_RECONCILIATION.json"),JSON.toJson(rows),StandardCharsets.UTF_8);}
        catch(IOException error){BannerClaim.LOGGER.error("Treasury reconciliation failed",error);}
    }

    /** Structured per-round combat trace with the existing engagement identifier. */
    static void combat(MinecraftServer server,String phase,String battleId,Object... facts){
        if(!recording||recordingLevel!=RecordingLevel.DIAGNOSTIC)return;
        Map<String,Object> detail=data(facts);
        detail.put("phase",phase);
        detail.put("battleId",battleId);
        event(server,"COMBAT_ROUND",detail);
    }

    static String start(MinecraftServer server,NpcKingdomManager.State state){
        if(recording)return "Recording already active: "+folder;
        reset();
        try{
            Path base=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("bannerclaim-simulations");
            Files.createDirectories(base);
            String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
            folder=base.resolve(stamp+"_"+UUID.randomUUID().toString().substring(0,8));
            Files.createDirectories(folder);
            events=new BufferedWriter(Files.newBufferedWriter(folder.resolve("EVENT_TIMELINE.jsonl"),
                StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW),1024*1024);
            emeraldLedger=new BufferedWriter(Files.newBufferedWriter(folder.resolve("TREASURY_LEDGER.jsonl"),
                StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW),262144);
            snapshotWriter=new AsyncSnapshotWriter(AsyncSnapshotWriter.configuredAsync());
            activeServer=server;recording=true;
            for(NpcKingdomManager.Kingdom k:state.kingdoms.values())
                openingTreasuries.put(k.kingdomId,k.treasury);
            event(server,"SESSION_START",data("kingdomCount",state.kingdoms.size(),"recordingLevel",recordingLevel.name(),"movementIntervalTicks",200,"militaryIntervalTicks",1200,"strategicIntervalTicks",36000));
            snapshot(server,state,"START");events.flush();
            return "Recording started: "+folder;
        }catch(IOException ex){close();return "Could not start recording: "+ex.getMessage();}
    }
    private static void lines(MinecraftServer server,String kingdom,String category,List<String> history,Map<String,List<String>> previous){
        String key=kingdom+"|"+category;
        List<String> old=previous.getOrDefault(key,List.of());
        int overlap=0;
        for(int count=Math.min(old.size(),history.size());count>0;count--){
            if(old.subList(old.size()-count,old.size()).equals(history.subList(0,count))){overlap=count;break;}
        }
        for(int i=overlap;i<history.size();i++){event(server,"HISTORY",data("kingdom",kingdom,"category",category,"entry",history.get(i)));changes++;}
        previous.put(key,new ArrayList<>(history));
    }
    static void observe(MinecraftServer server,NpcKingdomManager.State state,String phase){
        if(!recording)return;
        if(phase.equals("FAST_FORWARD_MOVEMENT")&&recordingLevel!=RecordingLevel.DIAGNOSTIC)return;
        if((phase.equals("FAST_FORWARD_MILITARY")||phase.equals("MOVEMENT")||phase.equals("MILITARY"))
            &&recordingLevel==RecordingLevel.STANDARD)return;
        for(NpcKingdomManager.Kingdom k:state.kingdoms.values()){
            String kid=k.kingdomId.toString();
            Map<String,Object> summaryData=data("treasury",k.treasury,"ai",k.ai,"posture",k.grandPosture,"ambition",k.longAmbition,"reason",k.grandReason,"nextDecision",k.nextDecision,"militaryPlan",k.militaryPlan,"economicDirective",k.economicDirective,"foreignAssessment",k.foreignAssessment,"focusScores",k.focusScores,"relations",k.relations,"weariness",k.warWeariness,"growth",k.growthProgress,"edictAssessment",k.edictAssessment);
            String summary=JSON.toJson(summaryData);
            if(!summary.equals(last.put(kid,summary))){event(server,"KINGDOM_CHANGE",data("kingdom",k.name,"kingdomId",kid,"phase",phase,"state",summaryData));changes++;}
            lines(server,k.name,"decisions",k.decisionHistory,lastHistory);
            lines(server,k.name,"economy",k.economyHistory,lastEconomy);
            lines(server,k.name,"military",k.militaryHistory,lastMilitary);
            lines(server,k.name,"politics",k.politicsHistory,lastPolitics);
            for(int i=0;i<k.territories.size();i++){
                NpcKingdomManager.Territory t=k.territories.get(i);String key=kid+"/hold/"+i;
                HoldingState current=new HoldingState(t.name,t.dimension,t.x,t.y,t.z,
                    t.garrisonSoldiers,t.garrisonLevel,t.reserve,t.capacity,t.active,
                    t.claimed,t.npcSiegeProgress,t.towerPlaced,t.towerTemplate);
                if(current.equals(lastHolding.get(key)))continue;
                lastHolding.put(key,current);
                Map<String,Object> holdData=data("name",t.name,"dimension",t.dimension,"x",t.x,"y",t.y,"z",t.z,"garrison",t.garrisonSoldiers,"garrisonLevel",t.garrisonLevel,"reserve",t.reserve,"capacity",t.capacity,"active",t.active,"claimed",t.claimed,"siegeProgress",t.npcSiegeProgress,"towerPlaced",t.towerPlaced,"towerTemplate",t.towerTemplate);
                event(server,"HOLD_CHANGE",data("kingdom",k.name,"holdIndex",i,"state",holdData));changes++;
            }
            for(NpcKingdomManager.NpcPatrol p:k.patrols){
                String key=kid+"/regiment/"+p.id;
                CompanyState prior=lastPatrol.get(key);
                if(prior!=null&&Objects.equals(prior.dimension,p.dimension)&&
                    prior.x==p.x&&prior.z==p.z&&prior.targetX==p.targetX&&prior.targetZ==p.targetZ&&
                    Objects.equals(prior.order,p.order)&&Objects.equals(prior.objective,p.objectiveKey)&&
                    prior.home==p.home&&prior.strength==p.strength&&
                    Objects.equals(prior.composition,p.composition)&&prior.roster.equals(p.roster)&&
                    prior.deployed==p.deployed&&Objects.equals(prior.assistAlly,p.assistAllyId))continue;
                CompanyState current=new CompanyState(p.dimension,p.x,p.z,p.targetX,p.targetZ,
                    p.order,p.objectiveKey,p.home,p.strength,p.composition,
                    List.copyOf(p.roster),p.deployed,p.assistAllyId);
                lastPatrol.put(key,current);
                if(prior!=null&&(!Objects.equals(prior.order,p.order)||
                    !Objects.equals(prior.objective,p.objectiveKey)||
                    prior.targetX!=p.targetX||prior.targetZ!=p.targetZ)){
                    event(server,"COMPANY_ORDER_TRANSITION",data("kingdom",k.name,
                        "companyId",p.id,"strength",p.strength,
                        "oldOrder",prior.order,"newOrder",p.order,
                        "oldObjective",prior.objective,"newObjective",p.objectiveKey,
                        "oldTargetX",prior.targetX,"oldTargetZ",prior.targetZ,
                        "newTargetX",p.targetX,"newTargetZ",p.targetZ,
                        "x",p.x,"z",p.z,"phase",phase));
                }
                Map<String,Object> companyData=data("id",p.id,"dimension",p.dimension,"x",p.x,"z",p.z,"targetX",p.targetX,"targetZ",p.targetZ,"order",p.order,"objective",p.objectiveKey,"home",p.home,"strength",p.strength,"composition",p.composition,"roster",p.roster,"deployed",p.deployed,"assistAlly",p.assistAllyId);
                event(server,"COMPANY_CHANGE",data("kingdom",k.name,"companyId",p.id,"phase",phase,"state",companyData));movements++;
            }
        }
    }
    static void snapshot(MinecraftServer server,NpcKingdomManager.State state,String reason){
        if(!recording)return;
        try{
            String name=String.format(Locale.ROOT,"SNAPSHOT_%05d_%s.json",++snapshots,reason.replaceAll("[^A-Za-z0-9_-]","_"));
            long captureStart=System.nanoTime();
            // Every call to Kingdom.save(), world-time read and state traversal
            // remains on Minecraft's authoritative server thread.
            Map<String,Object> full=new LinkedHashMap<>();full.put("serverTick",server.getTickCount());full.put("worldTime",server.overworld().getGameTime());full.put("npcVirtualTime",NpcKingdomManager.simulationNow(server));full.put("reason",reason);
            Map<String,String> kingdoms=new LinkedHashMap<>();for(NpcKingdomManager.Kingdom k:state.kingdoms.values())kingdoms.put(k.kingdomId.toString(),k.save().toString());
            full.put("kingdomNbtSnbt",kingdoms);
            full.put("tradeRoutes",state.tradeRoutes.values().stream().map(v->v.save().toString()).toList());
            full.put("foreignPolicies",state.foreignPolicies.values().stream().map(v->v.save().toString()).toList());
            full.put("foreignTreaties",state.foreignTreaties.values().stream().map(v->v.save().toString()).toList());
            // Detached primitive maps, never mutable world/kingdom state.
            full.put("disruptedTradeUntil",new LinkedHashMap<>(state.disruptedTradeUntil));
            full.put("tradeRefusalUntil",new LinkedHashMap<>(state.tradeRefusalUntil));
            measure("LOGGER_SNAPSHOT_CAPTURE",System.nanoTime()-captureStart);
            long submitStart=System.nanoTime();
            snapshotWriter.write(folder.resolve(name),()->JSON.toJson(jsonSafe(full)));
            measure("LOGGER_SNAPSHOT_SUBMIT",System.nanoTime()-submitStart);
            event(server,"SNAPSHOT",data("file",name,"reason",reason,"kingdoms",kingdoms.size()));
            observe(server,state,reason);
        }catch(RuntimeException ex){BannerClaim.LOGGER.error("Kingdom debugger snapshot failed",ex);}
    }
    /** A mid-run Dump is useful for performance analysis without waiting for
     * the requested cycles to finish. Uses aggregate metrics only; no new scans. */
    private static void saveLivePerformance(MinecraftServer server){
        if(!automatedRun||finalizingRun||!recording)return;
        long elapsed=Math.max(1,System.nanoTime()-startedNanos);
        long completed=Math.max(0,(NpcKingdomManager.simulationNow(server)-startedVirtualTick)/36000L);
        long cpu=startedCpuNanos>=0?CPU.getCurrentThreadCpuTime()-startedCpuNanos:-1;
        Map<String,Object> subsystems=new LinkedHashMap<>();
        for(var entry:METRICS.entrySet())subsystems.put(entry.getKey(),entry.getValue().asMap());
        Map<String,Object> report=data("status","RUNNING_CHECKPOINT",
            "requestedCycles",requestedCycles,"completedCycles",completed,
            "startEpochMillis",startedEpochMillis,"elapsedRealSeconds",elapsed/1e9,
            "cyclesPerRealSecond",completed*1e9/elapsed,
            "serverThreadCpuMs",cpu<0?null:cpu/1e6,
            "timelineEvents",serial,"decisionsExamined",decisions,
            "decisionsSuppressed",suppressedDecisions,"subsystems",subsystems,
            "profilingNote","Mid-run server-thread timings; client frame times are not included. Server thread CPU also includes non-Banner-Claims work.");
        try{Files.writeString(folder.resolve("PERFORMANCE_REPORT.json"),JSON.toJson(report),StandardCharsets.UTF_8);}
        catch(IOException ex){BannerClaim.LOGGER.error("Could not write live performance checkpoint",ex);}
    }
    static String dump(MinecraftServer server,NpcKingdomManager.State state){
        if(folder==null)return "No recording session. Start recording first.";
        if(recording){snapshot(server,state,"DUMP");event(server,"DUMP",data("events",serial,"changes",changes,"companyChanges",movements));
            saveLivePerformance(server);}

        try{
            // A user-requested dump must not return before queued snapshots
            // actually exist on disk.
            if(snapshotWriter!=null)snapshotWriter.drain();
            if(events!=null)events.flush();
            if(emeraldLedger!=null)emeraldLedger.flush();
            String report="# Realmforge simulation trace\n\n"+
                "- Directory: `"+folder+"`\n- Recording: "+(recording&&!finalizingRun)+"\n- World time: "+server.overworld().getGameTime()+
                "\n- Kingdoms: "+state.kingdoms.size()+"\n- Events: "+serial+"\n- State and history changes: "+changes+
                "\n- Regiment state changes: "+movements+"\n- Decision evaluations examined: "+decisions+"\n- Identical decision evaluations suppressed: "+suppressedDecisions+"\n- Full snapshots: "+snapshots+
                "\n\nEVENT_TIMELINE.jsonl has chronological structured state changes. SNAPSHOT files contain full serialized kingdom state (SNBT inside JSON) including troops, holds and upgrades.\n";
            Files.writeString(folder.resolve("SIMULATION_REPORT.md"),report,StandardCharsets.UTF_8);
            return "Dump saved to "+folder;
        }catch(IOException ex){return "Dump failed: "+ex.getMessage();}
    }
    static String stop(MinecraftServer server,NpcKingdomManager.State state){if(!recording)return "Recording is not active";String message=dump(server,state);close();return message+" (recording stopped)";}
    private static void close(){
        recording=false;
        if(snapshotWriter!=null){
            try{snapshotWriter.close();}
            catch(RuntimeException error){BannerClaim.LOGGER.error("Snapshot IO failed during recorder shutdown",error);}
            snapshotWriter=null;
        }
        for(BufferedWriter writer:new BufferedWriter[]{events,emeraldLedger})if(writer!=null)
            try{writer.flush();writer.close();}catch(IOException ex){BannerClaim.LOGGER.error("Closing kingdom trace",ex);}
        events=null;emeraldLedger=null;activeServer=null;
    }
}
