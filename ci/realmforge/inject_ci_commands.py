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

    // Disposable cross-process persistence fixture for the real Minecraft
    // SavedData and Kingdom.save/load path. Never ships in the gameplay JAR.
    private static int ciWarMemoryWriteFixture(CommandSourceStack source){
        MinecraftServer server=source.getServer();State s=state(server);
        Kingdom k=s.kingdoms.get("khazrad");
        if(s.kingdoms.size()!=8||k==null||k.territories.size()!=1)
            throw new IllegalStateException("Expected 8 fresh kingdom starts");
        String opponent="aeloria";
        if(k.warOpeningMemory.containsKey(opponent))
            throw new IllegalStateException("Unexpected existing war-opening memory");
        k.warOpeningMemory.put(opponent,
            new WarOpeningMemory("test:unchanged-siege", -8, -20, true));
        s.setDirty();
        return reply(source,"CI_WAR_MEMORY_PREPARED PASS owner=khazrad target=aeloria"+
            " failed=true local=-8 field=-20");
    }
    private static int ciWarMemoryReadFixture(CommandSourceStack source){
        MinecraftServer server=source.getServer();State s=state(server);
        Kingdom k=s.kingdoms.get("khazrad");
        if(s.kingdoms.size()!=8||k==null)throw new IllegalStateException(
            "Saved quickstart kingdoms missing after real server restart");
        WarOpeningMemory mem=k.warOpeningMemory.get("aeloria");
        if(mem==null||!mem.failed()||
            !"test:unchanged-siege".equals(mem.objectiveKey())||
            mem.localMargin()!=-8||mem.fieldMargin()!=-20)
            throw new IllegalStateException("Saved war memory did not survive reload");
        if(NpcKingdomStability.repeatWarOpeningAllowed(true,false,-8,-8,-20,-20)||
            !NpcKingdomStability.repeatWarOpeningAllowed(true,false,-8,2,-20,-10))
            throw new IllegalStateException("Reloaded memory readiness invariants failed");
        return reply(source,"CI_WAR_MEMORY_RELOADED PASS kingdoms=8 failed=true"+
            " local=-8 field=-20 same_target_blocked=true improved_allowed=true");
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
              .then(Commands.literal("war-memory-write").executes(c->safe(c.getSource(),()->
                  ciWarMemoryWriteFixture(c.getSource()))))
              .then(Commands.literal("war-memory-read").executes(c->safe(c.getSource(),()->
                  ciWarMemoryReadFixture(c.getSource()))))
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
