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
    once('      e.getDispatcher().register(root);\n',
'''      // The temporary CI runner sets this environment variable. Server-world
      // users on the original development commit never receive these commands.
      if("true".equalsIgnoreCase(System.getenv("REALMFORGE_CI_TESTMODE"))){
          root.then(Commands.literal("ci")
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
