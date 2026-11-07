#!/usr/bin/env python3
"""Inject disposable CI-only RCON control hooks into a checked-out target mod.

This edits *only the ephemeral GitHub runner working copy*, not the development
commit or saved files. It fails loudly if the target code's known structural
anchors have moved; never silently reimplement production simulation rules.
"""
import argparse
from pathlib import Path

def main(path):
    src=path.read_text(encoding="utf-8")
    original=src
    if 'ciLastOutcome=' in src or 'literal("ci")' in src:
        raise RuntimeError("Target already has CI hooks; refuse double-instrumentation")
    def once(old,new,label):
        nonlocal src
        n=src.count(old)
        if n!=1:
            raise RuntimeError(f"Cannot safely adapt target: {label}; expected 1 exact anchor, got {n}")
        src=src.replace(old,new,1)

    once('    private static FastForward fastForward;\n',
         '    private static FastForward fastForward;\n'
         '    // Injected on the temporary CI checkout only; never committed to gameplay source.\n'
         '    private static String ciLastOutcome="NONE";\n'
         '    private static long ciLastCompletedCycles=0;\n','runtime status')
    once('        fastForward=null;\n        enabled=true;adminViewers.clear();',
         '        fastForward=null;ciLastOutcome="NONE";ciLastCompletedCycles=0;\n'
         '        enabled=true;adminViewers.clear();','session reset')
    once('        fastForward=new FastForward(server.getTickCount(),simulationNow(server),cycles);\n',
         '        fastForward=new FastForward(server.getTickCount(),simulationNow(server),cycles);\n'
         '        ciLastOutcome="RUNNING";ciLastCompletedCycles=0;\n','fast-forward start')
    once('        fastForward=null;\n        KingdomSimulationDebugger.endRun',
         '        fastForward=null;\n'
         '        ciLastOutcome=completed?"COMPLETED":"CANCELED";\n'
         '        ciLastCompletedCycles=(job.virtualTick-job.initialVirtualTick)/36000L;\n'
         '        KingdomSimulationDebugger.endRun','fast-forward completion')
    once(
'''    static int quickstart(CommandSourceStack src){
        MinecraftServer server=src.getServer();State s=state(server);
        ServerLevel world=server.overworld();
        if(!(src.getEntity() instanceof ServerPlayer admin))
            throw new IllegalArgumentException("Quickstart must be run by an in-game admin so the 8000-block radius can be centred on their position");
        if(admin.serverLevel()!=world)
            throw new IllegalArgumentException("Run Quickstart in the Overworld; outposts are placed around your current Overworld position");
        final int centerX=admin.blockPosition().getX();
        final int centerZ=admin.blockPosition().getZ();
        String dimension=world.dimension().location().toString();''',
'''    static int quickstart(CommandSourceStack src){
        if(!(src.getEntity() instanceof ServerPlayer admin))
            throw new IllegalArgumentException("Quickstart must be run by an in-game admin so the 8000-block radius can be centred on their position");
        if(admin.serverLevel()!=src.getServer().overworld())
            throw new IllegalArgumentException("Run Quickstart in the Overworld; outposts are placed around your current Overworld position");
        return quickstartAt(src,admin.blockPosition().getX(),admin.blockPosition().getZ());
    }
    private static int quickstartAt(CommandSourceStack src,int centerX,int centerZ){
        MinecraftServer server=src.getServer();State s=state(server);
        ServerLevel world=server.overworld();
        String dimension=world.dimension().location().toString();''',
        'quickstart delegation')
    once('    static int quickstart(CommandSourceStack src){\n',
'''
    // CI-only real AI fixture, never committed to the gameplay source.
    private static int ciHomeWithdrawFixture(CommandSourceStack source){
        MinecraftServer server=source.getServer();State s=state(server);
        Kingdom k=s.kingdoms.get("saharim");
        if(k==null||k.territories.size()!=1||!k.territories.get(0).claimed)
            throw new IllegalArgumentException("CI fixture requires Saharim's claimed capital");
        if(warActive(server,s,k))throw new IllegalArgumentException("CI fixture requires peace");
        Territory home=k.territories.get(0);
        k.patrols.clear();home.active=0;home.reserve=0;home.garrisonSoldiers=0;
        home.garrisonRoster.clear();
        home.infrastructure.clear();
        home.infrastructure.restore(HoldingInfrastructure.Category.FARMS,1,"");
        home.infrastructure.restore(HoldingInfrastructure.Category.MARKET,1,"");
        home.infrastructure.restore(HoldingInfrastructure.Category.BARRACKS,1,"");
        k.campaignObjectives.clear();k.campaignTarget="";k.opportunityTarget="";
        k.strategicFocus="ECONOMIC_DEVELOPMENT";
        for(int i=0;i<4;i++){
            NpcPatrol p=new NpcPatrol(k.name+" CI Withdraw "+(i+1),home,0,composition(k));
            generateRoster(k,p);p.strength=p.roster.size();
            p.order="WITHDRAW";p.objectiveKey="";p.savedOrder="";
            p.retreatUntil=simulationNow(server)-1L;p.disorganizedStacks=0;p.battlefieldRetreating=false;
            p.x=home.x;p.z=home.z;p.targetX=home.x;p.targetZ=home.z;
            k.patrols.add(p);home.active++;
        }
        k.treasury=102;k.economicStagnationCycles=12;
        k.lastWarObservedTick=simulationNow(server)-4L*36000L;
        k.demobilizationCooldownUntil=0L;
        int income=holdingIncome(k)+activeTradeIncome(s,k);
        int cost=netEconomicUpkeep(k)+foreignUpkeep(s,k)+edictUpkeep(k);
        if(activeCompanies(k)!=4||cost<income)
            throw new IllegalStateException("Fixture invalid: companies="+activeCompanies(k)+
                ", income="+income+", upkeep="+cost);
        int treasuryBefore=k.treasury;
        String decision=optimizeFieldArmy(server,s,k,false,false);
        if(activeCompanies(k)!=3||k.treasury<=treasuryBefore||
            !decision.contains("demobilized"))
            throw new IllegalStateException("Safe home MUSTER not released by production AI: "+
                decision+" remaining="+activeCompanies(k));
        for(NpcPatrol p:k.patrols)if(!"WITHDRAW".equals(p.order)||p.deployed||
                !p.objectiveKey.isBlank())throw new IllegalStateException(
                "Fixture unexpectedly altered surviving regiments");
        s.setDirty();
        return reply(source,"CI_HOME_WITHDRAW PASS income="+income+" upkeep="+cost+
            " before=4 after="+activeCompanies(k)+
            " treasury="+treasuryBefore+"->"+k.treasury);
    }

    // Disposable garrison fixture: real roster-preserving occupation transfer
    // followed by the production portfolio planner. Restore original kingdom
    // from NBT before any normal real-world strategic cycles begin.
    private static int ciOccupationGarrisonFixture(CommandSourceStack source){
        MinecraftServer server=source.getServer();State s=state(server);
        Kingdom k=s.kingdoms.get("saharim");
        if(k==null||k.territories.size()!=1||warActive(server,s,k))
            throw new IllegalStateException("Occupation fixture requires fresh Saharim starting capital");
        CompoundTag prior=k.save();
        try{
            Territory home=k.territories.get(0);
            Territory held=new Territory("CI Recovered Border Fort",home.dimension,
                home.x+16000,home.z+16000);
            held.claimed=true;held.garrisonLevel=1;
            held.recentlyCapturedAt=simulationNow(server);
            List<NpcPatrol> victors=new ArrayList<>();
            for(int i=0;i<2;i++){
                NpcPatrol patrol=new NpcPatrol("CI Capturing Army "+i,home,0,composition(k));
                generateRoster(k,patrol);patrol.strength=patrol.roster.size();
                patrol.reconcileSoldierIds();
                victors.add(patrol);
            }
            int detached=occupationDetachment(server,s,k,held,victors);
            if(detached!=10||held.garrisonSoldiers!=10)
                throw new IllegalStateException("Actual production occupation failed: "+detached);
            k.territories.add(held);
            // A kingdom is at war, but the newly secured holding is outside
            // immediate attack range. Baseline policy recognizes it as a rear
            // holding and quickly fires real occupation guards despite solvency.
            rebalanceGarrisons(server,s,k,true,false);
            int solvent=held.garrisonSoldiers;
            int solventTarget=held.garrisonPolicyTarget;
            // Same real policy, forced financial stress with no local attackers.
            // Protected survivors must become available for genuine necessary cuts.
            rebalanceGarrisons(server,s,k,true,true);
            int distress=held.garrisonSoldiers;
            return reply(source,"CI_OCCUPATION_GARRISON PASS before=10 solvent="+solvent+
                " solventTarget="+solventTarget+" distress="+distress+
                " roster_survivors_removed_from_army="+detached);
        }finally{
            s.kingdoms.put(lower(k),Kingdom.load(prior));
            s.setDirty();
        }
    }

    static int quickstart(CommandSourceStack src){
''', 'CI home muster scenario')
    once('      e.getDispatcher().register(root);\n',
'''      // The temporary CI runner sets this environment variable. Server-world
      // users on the original development commit never receive these commands.
      if("true".equalsIgnoreCase(System.getenv("REALMFORGE_CI_TESTMODE"))){
          root.then(Commands.literal("ci")
              .then(Commands.literal("home-withdraw-fixture").executes(c->safe(c.getSource(),()->
                  ciHomeWithdrawFixture(c.getSource()))))
              .then(Commands.literal("occupation-garrison-fixture").executes(c->safe(c.getSource(),()->
                  ciOccupationGarrisonFixture(c.getSource()))))
              .then(Commands.literal("quickstart").executes(c->safe(c.getSource(),()->
                  quickstartAt(c.getSource(),0,0))))
              .then(Commands.literal("start").then(Commands.argument("cycles",IntegerArgumentType.integer(1,1000))
                  .executes(c->safe(c.getSource(),()->{
                      int count=state(c.getSource().getServer()).kingdoms.size();
                      if(count!=8)throw new IllegalArgumentException("CI test requires eight initialized kingdoms, found "+count);
                      String message=startFastForward(c.getSource().getServer(),num(c,"cycles"));
                      if(!message.startsWith("Fast-forward started:"))throw new IllegalArgumentException(message);
                      return reply(c.getSource(),message);
                  }))))
              .then(Commands.literal("checkpoint").executes(c->safe(c.getSource(),()->
                  reply(c.getSource(),KingdomSimulationDebugger.dump(
                      c.getSource().getServer(),state(c.getSource().getServer()))))))
              .then(Commands.literal("cancel").executes(c->safe(c.getSource(),()->
                  reply(c.getSource(),stopFastForward(c.getSource().getServer(),false)))))
              .then(Commands.literal("status").executes(c->{
                  FastForward f=fastForward;
                  long completed=f==null?ciLastCompletedCycles:
                      (f.virtualTick-f.initialVirtualTick)/36000L;
                  return reply(c.getSource(),"CI_SIM status="+(f==null?ciLastOutcome:"RUNNING")+
                      " completedCycles="+completed+" requestedCycles="+(f==null?0:f.cycles)+
                      " kingdoms="+state(c.getSource().getServer()).kingdoms.size()+
                      " virtualTick="+simulationNow(c.getSource().getServer()));
              })));
      }
      e.getDispatcher().register(root);
''','CI command registration')
    if len(src)-len(original)<2000:
        raise RuntimeError("CI injection suspiciously short; refusing to write")
    path.write_text(src,encoding="utf-8")
    print(f"Applied CI-only Realmforge integration to {path} (+{len(src)-len(original)} characters); developer source commit unchanged.")

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("source",type=Path)
    args=parser.parse_args()
    main(args.source)
