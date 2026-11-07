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
    # Optional reproducible starting kingdom fixture for matched-source comparisons.
    # Does not alter developer commit; only the temporary CI runner's source.
    once('            Kingdom k=new Kingdom(name);k.culture=culture;k.ai=true;\n',
'''            Kingdom k=new Kingdom(name);k.culture=culture;k.ai=true;
            if("true".equalsIgnoreCase(System.getenv("REALMFORGE_CI_FIXED_START"))){
                String ciSeed=System.getenv("REALMFORGE_CI_SEED");
                if(ciSeed==null||ciSeed.isBlank())
                    throw new IllegalStateException("CI fixed start requires the world seed");
                UUID stableId=UUID.nameUUIDFromBytes(
                    ("realmforge:ci:pairedworld:v1:"+ciSeed+":"+k.name)
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                k.kingdomId=stableId;
                k.primaryType=KingdomIdentity.defaultId(KingdomIdentity.PRIMARY,stableId,0x1A32);
                k.secondaryType=KingdomIdentity.defaultId(KingdomIdentity.SECONDARY,stableId,0x4B51);
                k.personality=KingdomIdentity.defaultId(KingdomIdentity.PERSONALITY,stableId,0xB1C2);
            }
''', 'fixed eight-kingdom identity and personality fixture')
    once('                String label=uniqueHoldingName(server,k,dimension,site.x(),site.z());\n',
'''                String label="true".equalsIgnoreCase(System.getenv("REALMFORGE_CI_FIXED_START"))
                    ? k.name+" Founding Hold"
                    : uniqueHoldingName(server,k,dimension,site.x(),site.z());
''', 'fixed founding hold names for paired worlds')
    # Scenario operations stay on this CI-only ephemeral server checkout.
    # The playable source commit, gameplay AI and normal quickstart remain intact.
    once('    static int quickstart(CommandSourceStack src){\n',
r'''    /** Test-lab fixture operations. Only injected into the disposable CI clone. */
    private static int ciScenarioCommand(CommandSourceStack source,String directive){
        MinecraftServer server=source.getServer();
        State state=state(server);
        String[] args=directive.strip().split("\\s+");
        if(args.length<2)throw new IllegalArgumentException("Scenario action requires arguments");
        String action=args[0].toLowerCase(Locale.ROOT);
        if("relation".equals(action)||"war".equals(action)||"peace".equals(action)){
            if(args.length<3)throw new IllegalArgumentException("Expected two kingdoms");
            Kingdom a=kingdom(source,args[1]),b=kingdom(source,args[2]);
            if(a==b)throw new IllegalArgumentException("Cannot set diplomacy with self");
            String ak="npc:"+a.name.toLowerCase(Locale.ROOT);
            String bk="npc:"+b.name.toLowerCase(Locale.ROOT);
            if("relation".equals(action)){
                if(args.length!=4)throw new IllegalArgumentException("relation A B score");
                int score=Integer.parseInt(args[3]);
                if(score < -100 || score > 100)throw new IllegalArgumentException("Score -100..100");
                DiplomacyManager.setScore(server,ak,bk,score);
            }else if("war".equals(action)){
                if(args.length!=3)throw new IllegalArgumentException("war A B");
                if(!DiplomacyManager.declareWar(server,ak,bk,true))
                    throw new IllegalArgumentException("Could not declare fixture war");
            }else{
                if(args.length!=3)throw new IllegalArgumentException("peace A B");
                DiplomacyManager.makePeace(server,ak,bk,0L);
            }
            state.setDirty();
            return reply(source,"CI_SCENARIO_OK "+directive);
        }
        if("vassal".equals(action)){
            if(args.length!=6)throw new IllegalArgumentException(
                "vassal subject liege ageCycles loyalty pressure");
            Kingdom subject=kingdom(source,args[1]);
            Kingdom master=kingdom(source,args[2]);
            if(subject==master||!subject.overlordId.isBlank()
                ||!master.overlordId.isBlank()||subject.territories.isEmpty()
                ||master.territories.isEmpty())
                throw new IllegalArgumentException("One-hop test vassal requires independent valid realms");
            int age=Integer.parseInt(args[3]);
            int loyalty=Integer.parseInt(args[4]);
            int pressure=Integer.parseInt(args[5]);
            if(age<12||age>500||loyalty<0||loyalty>100||pressure<0||pressure>100)
                throw new IllegalArgumentException("Vassal fixture loyalty/age out of range");
            long now=simulationNow(server);
            subject.overlordId=master.kingdomId.toString();
            subject.vassalizedAt=now-age*VassalagePolicy.TRIBUTE_CYCLE_TICKS;
            subject.lastTributeCycleAt=now;
            subject.lastAutonomyCycleAt=now-1L;
            subject.lastTributePaid=0;
            subject.vassalTributePercent=VassalagePolicy.BASE_TRIBUTE_PERCENT;
            subject.feudalLoyalty=loyalty;
            subject.independencePressure=pressure;
            subject.campaignObjectives.clear();
            subject.nationalObjectives.clear();
            subject.campaignTarget="";
            subject.opportunityTarget="";
            state.setDirty();
            return reply(source,"CI_SCENARIO_OK "+directive);
        }
        Kingdom k=kingdom(source,args[1]);
        if("inspect".equals(action)){
            if(args.length!=2)throw new IllegalArgumentException("inspect kingdom");
            return reply(source,"CI_SCENARIO_INSPECT kingdom="+k.name+" holdings="+
                k.territories.size()+" treasury="+k.treasury+" growth="+
                k.growthProgress+" growthmilli="+k.growthMilli+
                " weariness="+k.warWeariness+" companies="+k.patrols.size());
        }
        if("treasury".equals(action)||"growth".equals(action)
            ||"growthmilli".equals(action)||"weariness".equals(action)){
            if(args.length!=3)throw new IllegalArgumentException(action+" kingdom amount");
            int value=Integer.parseInt(args[2]);
            if("treasury".equals(action)){
                if(value<0||value>1000000)throw new IllegalArgumentException("Treasury 0..1000000");
                k.treasury=value;
            }else if("growth".equals(action)){
                if(value<0||value>1000000)throw new IllegalArgumentException("Growth 0..1000000");
                k.growthProgress=value;
            }else if("growthmilli".equals(action)){
                if(value<0||value>1000000)throw new IllegalArgumentException("Growth milli 0..1000000");
                k.growthMilli=value;
            }else{
                if(value<0||value>100)throw new IllegalArgumentException("War weariness 0..100");
                k.warWeariness=value;
            }
        }else if("move".equals(action)||"hold".equals(action)){
            if(args.length!=4)throw new IllegalArgumentException(action+" kingdom x z");
            int x=Integer.parseInt(args[2]),z=Integer.parseInt(args[3]);
            String dim=server.overworld().dimension().location().toString();
            if(Math.abs((long)x)>10000000L||Math.abs((long)z)>10000000L
                ||x%16!=8||z%16!=8
                ||!server.overworld().getWorldBorder().isWithinBounds(
                    new BlockPos(x,server.overworld().getSeaLevel(),z)))
                throw new IllegalArgumentException("Coordinates must be valid 16n+8 Overworld positions");
            if("move".equals(action)){
                if(k.territories.size()!=1||!k.patrols.isEmpty())
                    throw new IllegalArgumentException("Move capitals before adding holdings or regiments");
                Territory t=k.territories.get(0);
                if(t.towerPlaced||!t.claimed||!t.dimension.equals(dim))
                    throw new IllegalArgumentException("Capital is not a movable virtual fixture claim");
                if(!siteSeparated(server,dim,x,z,ClaimEvents.npcOwnerId(k.name))
                    ||!dryExpansionSite(server,dim,x,z))
                    throw new IllegalArgumentException("Capital relocation site is not claim-safe");
                if(!ClaimEvents.npcHoldingExists(server.overworld(),
                    new BlockPos(t.x,t.y,t.z),k.name))
                    throw new IllegalStateException("Original capital saved claim is missing");
                int previousX=t.x,previousZ=t.z;
                ClaimEvents.unregisterNpcHolding(server,dim,previousX,previousZ,k.name);
                if(!ClaimEvents.registerNpcHolding(server,dim,x,z,k.name,t.name,3)){
                    if(!ClaimEvents.registerNpcHolding(server,dim,previousX,previousZ,k.name,t.name,3))
                        throw new IllegalStateException("FATAL: original claim could not be restored");
                    throw new IllegalStateException("New claim registration refused; previous claim restored");
                }
                t.x=x;t.z=z;t.pending=true;
            }else{
                if(k.territories.size()>=32)
                    throw new IllegalArgumentException("Kingdom already at 32 real holdings");
                if(!siteSeparated(server,dim,x,z,ClaimEvents.npcOwnerId(k.name))
                    ||!dryExpansionSite(server,dim,x,z))
                    throw new IllegalArgumentException("Outpost location violates real claim separation or terrain");
                String name=k.name+" CI Hold "+k.territories.size();
                if(!ClaimEvents.registerNpcHolding(server,dim,x,z,k.name,name,3))
                    throw new IllegalArgumentException("NPC claim registry rejected CI holding");
                Territory t=new Territory(name,dim,x,z);
                t.claimed=true;t.pending=true;t.y=0;t.garrisonSoldiers=0;
                foundBy(t,k);k.territories.add(t);
            }
            invalidateGeopoliticalGeometry();
        }else if("garrison".equals(action)||"reserve".equals(action)
            ||"army".equals(action)||"infra".equals(action)){
            if(args.length<4)throw new IllegalArgumentException(action+" kingdom index value");
            int index=Integer.parseInt(args[2]);
            Territory t=territory(k,index);
            if(!t.claimed)throw new IllegalArgumentException("Fixture requires registered holding");
            if("garrison".equals(action)){
                if(args.length!=4)throw new IllegalArgumentException("garrison kingdom index soldiers");
                int value=Integer.parseInt(args[3]);
                if(value<0||value>garrisonCapacity(t))
                    throw new IllegalArgumentException("Garrison beyond real holding capacity");
                t.garrisonSoldiers=value;t.garrisonRoster.clear();t.reconcileGarrisonRoster();
            }else if("reserve".equals(action)){
                if(args.length!=4)throw new IllegalArgumentException("reserve kingdom index soldiers");
                int value=Integer.parseInt(args[3]);
                if(value<0||value>10000)throw new IllegalArgumentException("Reserve 0..10000");
                t.reserve=value;
            }else if("army".equals(action)){
                if(args.length!=4)throw new IllegalArgumentException("army kingdom holding-index companies");
                int value=Integer.parseInt(args[3]);
                if(value<0||value>12)throw new IllegalArgumentException("Companies 0..12 per order");
                if(value>localDeploymentCap(t)-t.active
                    ||value>companyCap(k)-k.patrols.size())
                    throw new IllegalArgumentException("Not enough real company deployment capacity");
                int establishment=RegimentTypes.plannedCount(composition(k));
                t.reserve=Math.max(t.reserve,establishment*value);
                for(int i=0;i<value;i++)if(createPatrol(k,index)==null)
                    throw new IllegalStateException("Company roster creation failed");
            }else{
                if(args.length!=6)
                    throw new IllegalArgumentException("infra kingdom index CATEGORY tier charter");
                HoldingInfrastructure.Category cat=HoldingInfrastructure.Category.valueOf(args[3]);
                int tier=Integer.parseInt(args[4]);
                String charter=args[5].equals("-")?"":args[5];
                String old=t.infrastructure.serialize();
                t.infrastructure.restore(cat,tier,charter);
                if(t.infrastructure.slotsUsed()>3
                    ||t.sizeChunks>HoldingInfrastructure.maxFootprint(t.infrastructure)){
                    t.infrastructure.deserialize(old,t.sizeChunks);
                    throw new IllegalArgumentException("Infrastructure exceeds available slots or fort footprint");
                }
            }
        }else throw new IllegalArgumentException("Unknown CI scenario action "+action);
        state.setDirty();
        return reply(source,"CI_SCENARIO_OK "+directive);
    }

    static int quickstart(CommandSourceStack src){
''', 'custom scenario fixture commands')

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

    static int quickstart(CommandSourceStack src){
''', 'CI home muster scenario')
    once('      e.getDispatcher().register(root);\n',
'''      // The temporary CI runner sets this environment variable. Server-world
      // users on the original development commit never receive these commands.
      if("true".equalsIgnoreCase(System.getenv("REALMFORGE_CI_TESTMODE"))){
          root.then(Commands.literal("ci")
              .then(Commands.literal("scenario")
                  .then(Commands.argument("directive", StringArgumentType.greedyString())
                      .executes(c->safe(c.getSource(),()->
                          ciScenarioCommand(c.getSource(),str(c,"directive"))))))
              .then(Commands.literal("home-withdraw-fixture").executes(c->safe(c.getSource(),()->
                  ciHomeWithdrawFixture(c.getSource()))))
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
    # Test production capital-submission settlement with two independent
    # attackers submitting in the SAME Minecraft server tick. The normal
    # NeoForge server-thread serializes settlements; only the first valid
    # claim can win. CI method is never present in shipped gameplay source.
    once('    static int quickstart(CommandSourceStack src){\n',
r'''    private static int ciCapitalRace(CommandSourceStack source,String firstName){
        MinecraftServer server=source.getServer();State s=state(server);
        Kingdom subject=s.kingdoms.get("khazrad");
        Kingdom first=s.kingdoms.get(firstName.toLowerCase(Locale.ROOT));
        Kingdom second=s.kingdoms.get("saharim".equalsIgnoreCase(firstName)
            ?"eastfold":"saharim");
        if(subject==null||first==null||second==null
            ||first==second||first==subject||second==subject)
            throw new IllegalArgumentException("Fixture must pick Saharim or Eastfold against Khazrad");
        if(subject.territories.size()!=1||!subject.overlordId.isBlank())
            throw new IllegalStateException("CI requires original independent final capital");
        Territory capital=subject.territories.get(0);
        if(!capital.claimed||capital.pending||!ClaimEvents.npcHoldingExists(
            server.overworld(),new BlockPos(capital.x,capital.y,capital.z),subject.name))
            throw new IllegalStateException("Real registered final capital unavailable");
        if(!enemies(server,first,subject)||!enemies(server,second,subject))
            throw new IllegalStateException("Both competitors must be at actual war with target");
        NpcPatrol primary=null,secondary=null;
        for(NpcPatrol p:first.patrols)if(p.strength>0){primary=p;break;}
        for(NpcPatrol p:second.patrols)if(p.strength>0){secondary=p;break;}
        if(primary==null||secondary==null)
            throw new IllegalStateException("Both competing armies require real saved companies");
        String subjectId=subject.kingdomId.toString();
        int capitalX=capital.x,capitalZ=capital.z,capitalCount=subject.territories.size();
        int oldSubjectMoney=subject.treasury,firstMoney=first.treasury,secondMoney=second.treasury;
        int oldSubjectSoldiers=mobileStrength(subject);
        long tick=simulationNow(server);
        capital.npcSiegeAttacker=first.name;
        capital.npcSiegeProgress=capital.sizeChunks*100;
        capital.garrisonSoldiers=0;
        capital.garrisonRoster.clear();
        // Attempt two mutually exclusive real production settlement calls with
        // NO server tick, no fast-forward and no intermediate external action.
        boolean winner=vassalizeLastCapital(server,s,first,subject,capital,primary);
        boolean loser=vassalizeLastCapital(server,s,second,subject,capital,secondary);
        if(!winner||loser||!first.kingdomId.toString().equals(subject.overlordId)
            ||!subject.kingdomId.toString().equals(subjectId)
            ||subject.territories.size()!=capitalCount
            ||subject.territories.get(0)!=capital
            ||capitalX!=capital.x||capitalZ!=capital.z
            ||!ClaimEvents.npcHoldingExists(server.overworld(),
                new BlockPos(capital.x,capital.y,capital.z),subject.name)
            ||firstMoney!=first.treasury||secondMoney!=second.treasury
            ||oldSubjectMoney!=subject.treasury
            ||oldSubjectSoldiers!=mobileStrength(subject)
            ||simulationNow(server)!=tick){
            throw new IllegalStateException("CI_CAPITAL_RACE FAIL competing submit results "+
                winner+"/"+loser+" subjectLiege="+subject.overlordId+
                " expected="+first.kingdomId+" tick="+tick);
        }
        s.setDirty();
        return reply(source,"CI_CAPITAL_RACE PASS winner="+first.name+
            " loser="+second.name+" attempts=2 submissions=1 rejected=1"+
            " capitalPreserved=true treasuryConserved=true"+
            " troopsNotMinted=true oneTick="+tick);
    }

    static int quickstart(CommandSourceStack src){
''', 'CI atomic capital settlement')
    once('              .then(Commands.literal("home-withdraw-fixture").executes(c->safe(c.getSource(),()->\n                  ciHomeWithdrawFixture(c.getSource()))))\n',
'''              .then(Commands.literal("home-withdraw-fixture").executes(c->safe(c.getSource(),()->
                  ciHomeWithdrawFixture(c.getSource()))))
              .then(Commands.literal("capital-race")
                  .then(Commands.argument("first", StringArgumentType.word())
                      .executes(c->safe(c.getSource(),()->
                          ciCapitalRace(c.getSource(),str(c,"first"))))))
''', 'CI atomic race command')
    if len(src)-len(original)<2000:
        raise RuntimeError("CI injection suspiciously short; refusing to write")
    path.write_text(src,encoding="utf-8")
    print(f"Applied CI-only Realmforge integration to {path} (+{len(src)-len(original)} characters); developer source commit unchanged.")

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("source",type=Path)
    args=parser.parse_args()
    main(args.source)
