package com.bannerclaim.ascendancy.command;

import com.bannerclaim.ascendancy.ClassCatalog;
import com.bannerclaim.ascendancy.lycanthrope.Lycanthrope;
import com.bannerclaim.ascendancy.lycanthrope.LycanthropeDesign;
import com.bannerclaim.ascendancy.lich.Lich;
import com.bannerclaim.ascendancy.lich.LichDesign;
import com.bannerclaim.ascendancy.ability.VampireAbilities;
import com.bannerclaim.ascendancy.ability.VampireForce;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.VampireGraph;
import com.bannerclaim.ascendancy.progression.DragonbornGraph;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class AscendancyCommands {
    private static int lycan(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx,int index)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        try {
            tell(ctx.getSource(),Lycanthrope.manage(ctx.getSource().getPlayerOrException(),
                    StringArgumentType.getString(ctx,"action"),StringArgumentType.getString(ctx,"choice"),index));
            return 1;
        } catch(IllegalArgumentException error) {
            ctx.getSource().sendFailure(Component.literal(error.getMessage()));return 0;
        }
    }
    private static void tell(net.minecraft.commands.CommandSourceStack s, String message) { s.sendSuccess(() -> Component.literal(message), false); }
    private static int lich(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx,String value,int index)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player=ctx.getSource().getPlayerOrException();
        try{
            String operation=StringArgumentType.getString(ctx,"action");
            tell(ctx.getSource(),Lich.manage(player,operation,value,index));
            if(operation.equals("start")||operation.equals("turn"))showCircuit(ctx.getSource(),Lich.view(player,Progress.load(player)));
            return 1;
        }catch(IllegalArgumentException error){
            ctx.getSource().sendFailure(Component.literal(error.getMessage()));return 0;
        }
    }
    private static void showCircuit(net.minecraft.commands.CommandSourceStack source,Lich.View view){
        if(view.circuit()==null)return;
        tell(source,"Outer / Middle / Inner · "+java.util.Arrays.toString(view.circuit().rings())+
                " → "+java.util.Arrays.toString(view.circuit().target())+" · /ascendancy lich turn cw <0..2> · /ascendancy lich seal");
    }
    /** Read-only diagnostics for Dragonborn saves originally written by v25.
     * The graph is recovered, but the ability runtime is not yet safely ported. */
    private static int showDragonCodex(net.minecraft.commands.CommandSourceStack source,Progress progress) {
        if(!"dragonborn".equals(progress.primary)){
            source.sendFailure(Component.literal("The Dragonborn Codex requires an existing Dragonborn character."));
            return 0;
        }
        tell(source,"Recovered Dragonborn Codex: "+progress.dragonDiscoveries.size()
            +" discoveries, "+progress.unlocked.size()+" saved unlocks. Runtime still pending.");
        for(var node:DragonbornGraph.nodes()){
            String state=progress.unlocked.contains(node.id())
                ?"SAVED AS UNLOCKED"
                :DragonbornGraph.check(progress.primary,progress.unlocked,
                    progress.dragonDiscoveries,progress.points,node.id());
            tell(source,node.name()+" ["+node.id()+"] — "+(state.isBlank()?"SEALED UNTIL RUNTIME RETURNS":state));
        }
        tell(source,"Five authored bloodlines remain sealed until their trials and forms are integrated.");
        return 1;
    }
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("ascendancy");
        root.then(Commands.literal("ossuary").executes(ctx->{
            var player=ctx.getSource().getPlayerOrException();
            if(!"lich".equals(Progress.load(player).primary)||!com.bannerclaim.ClaimEvents.openOssuary(player)){
                ctx.getSource().sendFailure(Component.literal("Open the Lich page through Pacts in singleplayer WebGUI, or use /ascendancy tree and /ascendancy lich."));
                return 0;
            }
            return 1;
        }));
        root.then(Commands.literal("moonledger").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            if (!"lycanthrope".equals(Progress.load(player).primary)) {
                ctx.getSource().sendFailure(Component.literal("Open Pacts in the Kingdom Ledger to discover the Lycanthrope calling."));
                return 0;
            }
            if (!com.bannerclaim.ClaimEvents.openMoonLedger(player)) {
                ctx.getSource().sendFailure(Component.literal("The Moon Ledger uses WebGUI in singleplayer. Use /ascendancy tree to review your Moon Rites."));
                return 0;
            }
            return 1;
        }));
        root.then(Commands.literal("dragon")
            .then(Commands.literal("codex").executes(ctx ->
                showDragonCodex(ctx.getSource(),Progress.load(ctx.getSource().getPlayerOrException())))));
        root.then(Commands.literal("status").executes(ctx -> {
            var p = Progress.load(ctx.getSource().getPlayerOrException());
            tell(ctx.getSource(), "Class: " + (p.primary.isEmpty()?"Unchosen":p.primary) + " | Archetype: " + (p.archetype.isEmpty()?"Unchosen":p.archetype) + " | Secondary: " + (p.secondary.isEmpty()?"None":p.secondary) + " | Points: " + p.points + " | Blood: " + p.blood + "/100 (" + com.bannerclaim.ascendancy.ability.VampireBalance.state(p.blood) + ") | Bloodrush: " + VampireForce.rushing(ctx.getSource().getPlayerOrException()) + " | Carrying: " + VampireForce.carrying(ctx.getSource().getPlayerOrException()) + " | Nodes: " + p.unlocked);
            return 1;
        }));
        root.then(Commands.literal("choose").then(Commands.argument("class", StringArgumentType.word()).suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(ClassCatalog.classes().keySet(), b)).executes(ctx -> {
            var player=ctx.getSource().getPlayerOrException(); var p=Progress.load(player);
            String id=StringArgumentType.getString(ctx,"class");
            // Do not trap new players in a half-restored Calling.
            if(id.equals("dragonborn")){
                ctx.getSource().sendFailure(Component.literal(
                    "Dragonborn selection is suspended until its ability runtime is recovered."));
                return 0;
            }
            if(id.equals("lycanthrope")&&p.primary.isBlank()){
                tell(ctx.getSource(),Lycanthrope.manage(player,"choose","",0));return 1;
            }
            if(id.equals("lich")&&p.primary.isBlank()){
                tell(ctx.getSource(),Lich.manage(player,"choose","",0));return 1;
            }
            if (!p.primary.isEmpty() || ClassCatalog.get(id)==null) { tell(ctx.getSource(),"Invalid class or primary already chosen. Admins can reset for testing."); return 0; }
            p.primary=id; p.points=1; if ("vampire".equals(id)) p.blood=com.bannerclaim.ascendancy.ability.VampireBalance.INITIAL_BLOOD; p.save(player); ProgressSync.send(player); tell(ctx.getSource(),"You awakened as a " + ClassCatalog.get(id).name() + ". You received 1 point."); return 1;
        })));
        root.then(Commands.literal("secondary").then(Commands.argument("class", StringArgumentType.word()).suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(ClassCatalog.classes().keySet(), b)).executes(ctx -> {
            var player=ctx.getSource().getPlayerOrException(); var p=Progress.load(player);
            String id=StringArgumentType.getString(ctx,"class");
            if(id.equals("dragonborn")){
                ctx.getSource().sendFailure(Component.literal("Dragonborn secondary abilities are not yet restored."));
                return 0;
            }
            if (p.primary.isEmpty() || !p.secondary.isEmpty() || id.equals(p.primary) || ClassCatalog.get(id)==null || !p.unlocked.contains("mastery")) { tell(ctx.getSource(),"Requires primary mastery and a different, unchosen secondary class."); return 0; }
            p.secondary=id; p.save(player); ProgressSync.send(player); tell(ctx.getSource(),"Secondary class bound: " + id + ". Hybrid nodes are planned for a later iteration."); return 1;
        })));
        root.then(Commands.literal("archetype").then(Commands.argument("path",StringArgumentType.word()).executes(ctx -> {
            var player=ctx.getSource().getPlayerOrException(); var p=Progress.load(player);
            String id=StringArgumentType.getString(ctx,"path");
            if (!p.selectArchetype(id)) { tell(ctx.getSource(),"Cannot select archetype. Requires mastery and an unchosen valid path."); return 0; }
            p.save(player); ProgressSync.send(player); tell(ctx.getSource(),"You ascended into " + id + ". This path is exclusive."); return 1;
        })));
        root.then(Commands.literal("tree").executes(ctx -> {
            var p = Progress.load(ctx.getSource().getPlayerOrException());
            if("dragonborn".equals(p.primary))return showDragonCodex(ctx.getSource(),p);
            if("lich".equals(p.primary)){
                var view=Lich.view(ctx.getSource().getPlayerOrException(),p);
                tell(ctx.getSource(),"Coherence "+view.coherence()+" · echoes Fierce / Still / Hollow "+java.util.Arrays.toString(view.echoes())+
                        " · "+view.ink()+" grave ink");
                for(var art:LichDesign.CATALOGUE.skills())
                    if(art.path().isBlank()||art.path().equals(p.archetype))
                        tell(ctx.getSource(),art.title()+" ("+art.id()+") · "+(view.owned().contains(art.key())?"Inscribed":"Unbound"));
                tell(ctx.getSource(),"Aim at a soul lantern on chiseled deepslate and use /ascendancy lich anchor. Start with /ascendancy lich start ossuary.");
                showCircuit(ctx.getSource(),view);
                return 1;
            }
            if ("lycanthrope".equals(p.primary)) {
                var player = ctx.getSource().getPlayerOrException();
                var view = Lycanthrope.view(player, p);
                tell(ctx.getSource(), view.phase() + " · " + view.marks() + " hunt marks · " + view.rites() + " rites");
                for (var art : LycanthropeDesign.CATALOGUE.skills()) {
                    if (!art.path().isEmpty() && !art.path().equals(p.archetype)) continue;
                    tell(ctx.getSource(), art.title() + " (" + art.id() + ") · " + (p.unlocked.contains(art.key()) ? "Learned" : "Rite available"));
                }
                if (view.trial()!=null) tell(ctx.getSource(),view.trial().instruction());
                tell(ctx.getSource(), "Start a rite with /ascendancy lycan trial <art>. Add 1, 2 or 3 to attempt a modulation after the base rite.");
                return 1;
            }
            if (!"vampire".equals(p.primary)) { tell(ctx.getSource(), "Open Pacts in the Kingdom Ledger to view the available callings."); return 0; }
            tell(ctx.getSource(), "Vampire graph: " + VampireGraph.nodes().size() + " authored nodes. Use /ascendancy inspect <id> to view requirements.");
            return 1;
        }));
        root.then(Commands.literal("inspect").then(Commands.argument("node",StringArgumentType.word())
            .suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(VampireGraph.nodes().stream().map(VampireGraph.Node::id),b))
            .executes(ctx -> {
                String id=StringArgumentType.getString(ctx,"node");
                var n=VampireGraph.get(id);
                if(n==null){tell(ctx.getSource(),"Unknown Vampire node: "+id);return 0;}
                var p=Progress.load(ctx.getSource().getPlayerOrException());
                String reason=VampireGraph.check(p,id);
                tell(ctx.getSource(),n.title()+" ["+n.kind()+" / "+n.discipline()+"] cost="+n.cost()+" - "+n.effect());
                tell(ctx.getSource(),"Any: "+n.anyParent()+" | All: "+n.allParents()+" | Excludes: "+n.excludes()+" | Archetype: "+n.archetype());
                tell(ctx.getSource(),reason.isEmpty()?"AVAILABLE TO PURCHASE":reason);
                return 1;
            })));
        root.then(Commands.literal("unlock").then(Commands.argument("node",StringArgumentType.word()).executes(ctx -> {
            var player=ctx.getSource().getPlayerOrException(); var p=Progress.load(player);
            String id=StringArgumentType.getString(ctx,"node");
            if (!p.unlock(id)) {
                String reason = "vampire".equals(p.primary) && VampireGraph.get(id)!=null ? VampireGraph.check(p,id) : "Node locked, unaffordable, already owned, or missing prerequisites.";
                tell(ctx.getSource(),reason); return 0;
            }
            p.save(player); ProgressSync.send(player); tell(ctx.getSource(),"Unlocked " + id + ". Points remaining: " + p.points); return 1;
        })));
        root.then(Commands.literal("blood").executes(ctx -> {
            var p = Progress.load(ctx.getSource().getPlayerOrException());
            tell(ctx.getSource(), "Blood reserve: " + p.blood + "/100. Aim at a nearby creature and use /ascendancy cast feed.");
            return 1;
        }));
        root.then(Commands.literal("cast")
            .then(Commands.argument("ability", StringArgumentType.word())
                .suggests((ctx,b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                    java.util.stream.Stream.concat(java.util.stream.Stream.concat(
                            java.util.stream.Stream.of("feed", "blood_drain", "heart_rupture", "predators_leap", "bloodrush", "monstrous_strength", "mesmerize", "mist_form"),
                            LycanthropeDesign.CATALOGUE.skills().stream().map(LycanthropeDesign.Skill::key)),
                            LichDesign.CATALOGUE.skills().stream().map(LichDesign.Skill::key)), b))
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    String ability = StringArgumentType.getString(ctx, "ability");
                    if(ability.startsWith("lich_")){
                        player.displayClientMessage(Component.literal(Lich.cast(player,ability)),true);
                        return 1;
                    }
                    String result = ability.startsWith("lycan_")?Lycanthrope.cast(player,ability):VampireAbilities.cast(player, ability);
                    tell(ctx.getSource(), result);
                    return 1;
                })));
        root.then(Commands.literal("lycan").then(Commands.argument("action",StringArgumentType.word())
            .then(Commands.argument("choice",StringArgumentType.word()).executes(ctx->lycan(ctx,0))
                .then(Commands.argument("index",IntegerArgumentType.integer(0,5))
                    .executes(ctx->lycan(ctx,IntegerArgumentType.getInteger(ctx,"index")))))));
        root.then(Commands.literal("lich").then(Commands.argument("action",StringArgumentType.word())
                .suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(
                        java.util.List.of("anchor","start","turn","seal","cancel","rank","path","reserve","finish"),b))
                .executes(ctx->lich(ctx,"",0))
                .then(Commands.argument("value",StringArgumentType.word()).executes(ctx->lich(ctx,StringArgumentType.getString(ctx,"value"),0))
                        .then(Commands.argument("index",IntegerArgumentType.integer(0,5))
                                .executes(ctx->lich(ctx,StringArgumentType.getString(ctx,"value"),IntegerArgumentType.getInteger(ctx,"index")))))));
        root.then(Commands.literal("admin").requires(s -> s.hasPermission(2))
            .then(Commands.literal("grant").then(Commands.argument("points", IntegerArgumentType.integer(1,10000)).executes(ctx -> {
                var player=ctx.getSource().getPlayerOrException(); var p=Progress.load(player);
                int n=IntegerArgumentType.getInteger(ctx,"points"); p.points=Math.min(100000,p.points+n); p.save(player);
                ProgressSync.send(player); tell(ctx.getSource(),"Granted " + n + " points."); return 1;
            })))
            .then(Commands.literal("reset").executes(ctx -> {
                var player=ctx.getSource().getPlayerOrException(); Lycanthrope.reset(player); Lich.reset(player); VampireAbilities.clear(player); new Progress().save(player); ProgressSync.send(player);
                tell(ctx.getSource(),"Ascendancy progression reset."); return 1;
            })));
        event.getDispatcher().register(root);
    }
}
