package com.bannerclaim.ascendancy.command;

import com.bannerclaim.ascendancy.ClassCatalog;
import com.bannerclaim.ascendancy.dragonborn.Dragonborn;
import com.bannerclaim.ascendancy.dragonborn.DragonCodex;
import com.bannerclaim.ascendancy.lycanthrope.Lycanthrope;
import com.bannerclaim.ascendancy.lycanthrope.LycanthropeDesign;
import com.bannerclaim.ascendancy.lich.Lich;
import com.bannerclaim.ascendancy.lich.LichDesign;
import com.bannerclaim.ascendancy.ability.VampireAbilities;
import com.bannerclaim.ascendancy.ability.VampireForce;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.VampireGraph;
import com.bannerclaim.ascendancy.planeswalker.Planeswalker;
import com.bannerclaim.ascendancy.planeswalker.PlaneswalkerCatalog;
import com.bannerclaim.ascendancy.planeswalker.PlanarAlignment;
import com.bannerclaim.ascendancy.planeswalker.Slipstream;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class AscendancyCommands {
    private static int slipstream(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx,
                                  String action, String node) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var result = Slipstream.configure(ctx.getSource().getPlayerOrException(), action, node);
        if (result.success()) tell(ctx.getSource(), result.message());
        else ctx.getSource().sendFailure(Component.literal(result.message()));
        return result.success() ? 1 : 0;
    }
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
    private static int dragon(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx, String value, int choice)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        try {
            tell(ctx.getSource(), Dragonborn.manage(ctx.getSource().getPlayerOrException(),
                    StringArgumentType.getString(ctx, "action"), value, choice));
            return 1;
        } catch (IllegalArgumentException error) {
            ctx.getSource().sendFailure(Component.literal(error.getMessage()));
            return 0;
        }
    }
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
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dragoncompanion").requires(source->source.hasPermission(2))
                .then(Commands.literal("levelup").then(Commands.argument("dragon",net.minecraft.commands.arguments.EntityArgument.entity())
                        .then(Commands.argument("levels",IntegerArgumentType.integer(1,99)).executes(ctx->{
                            if(!(net.minecraft.commands.arguments.EntityArgument.getEntity(ctx,"dragon") instanceof com.bannerclaim.ascendancy.dragonborn.DragonCompanion dragon)) {
                                ctx.getSource().sendFailure(Component.literal("Select a dragon companion."));
                                return 0;
                            }
                            dragon.awardCombatXp(100*IntegerArgumentType.getInteger(ctx,"levels"));
                            tell(ctx.getSource(),"Companion experience granted.");
                            return 1;
                        }))))
                .then(Commands.literal("tame").executes(ctx->companionCommand(ctx.getSource(),null,0,true)))
                .then(Commands.literal("spawn").then(Commands.argument("species",net.minecraft.commands.arguments.ResourceLocationArgument.id())
                        .then(Commands.argument("stage",IntegerArgumentType.integer(1,3))
                                .executes(ctx->companionCommand(ctx.getSource(),net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx,"species").toString(),IntegerArgumentType.getInteger(ctx,"stage"),false))
                                .then(Commands.literal("tamed").executes(ctx->companionCommand(ctx.getSource(),net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx,"species").toString(),IntegerArgumentType.getInteger(ctx,"stage"),true)))))));
        var root = Commands.literal("ascendancy");
        root.then(Commands.literal("planeswalker")
            .then(Commands.literal("codex").executes(ctx -> {
                if (com.bannerclaim.ClaimEvents.openPlaneswalkerCodex(ctx.getSource().getPlayerOrException())) return 1;
                ctx.getSource().sendFailure(Component.literal("The Planar Atlas uses the embedded Web Ledger in singleplayer."));
                return 0;
            }))
            .then(Commands.literal("trial")
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> {
                    if (Planeswalker.beginTrial(ctx.getSource().getPlayerOrException())) return 1;
                    ctx.getSource().sendFailure(Component.literal("Use a character with no existing Calling for the Farstrider trial."));
                    return 0;
                }))
            .then(Commands.literal("unlock_rift_step").executes(ctx -> {
                if (Planeswalker.unlockRiftStep(ctx.getSource().getPlayerOrException())) {
                    tell(ctx.getSource(), "Rift Step unlocked.");
                    return 1;
                }
                ctx.getSource().sendFailure(Component.literal("Complete a Farstrider Alignment first. Rift Step can be unlocked once."));
                return 0;
            }))
            .then(Commands.literal("slipstream")
                .then(Commands.literal("learn").executes(ctx -> slipstream(ctx, "learn_slipstream", "")))
                .then(Commands.literal("equip").executes(ctx -> slipstream(ctx, "equip_slipstream", "")))
                .then(Commands.literal("unequip").executes(ctx -> slipstream(ctx, "equip_base", "")))
                .then(Commands.literal("upgrade").then(Commands.argument("node", StringArgumentType.word())
                    .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                        Slipstream.upgradeNames(), builder))
                    .executes(ctx -> slipstream(ctx, "learn_slipstream_node", Slipstream.ID + "/" + StringArgumentType.getString(ctx, "node"))))))
            .then(Commands.literal("align")
                .then(Commands.literal("start").executes(ctx -> PlanarAlignment.start(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("show").executes(ctx -> PlanarAlignment.show(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("shift").then(Commands.argument("sheet", IntegerArgumentType.integer(1, 2))
                    .then(Commands.argument("x", IntegerArgumentType.integer(-2, 2))
                        .then(Commands.argument("z", IntegerArgumentType.integer(-2, 2))
                            .executes(ctx -> PlanarAlignment.shift(ctx.getSource().getPlayerOrException(),
                                    IntegerArgumentType.getInteger(ctx, "sheet"), IntegerArgumentType.getInteger(ctx, "x"),
                                    IntegerArgumentType.getInteger(ctx, "z")))))))
                .then(Commands.literal("seal").then(Commands.argument("bank", StringArgumentType.word())
                    .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(java.util.List.of("near", "far"), builder))
                    .executes(ctx -> PlanarAlignment.seal(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "bank")))))));
        root.then(Commands.literal("codex").executes(ctx -> {
            var p = ctx.getSource().getPlayerOrException();
            if (Dragonborn.CLASS.equals(Progress.load(p).primary) && com.bannerclaim.ClaimEvents.openDragonCodex(p)) return 1;
            ctx.getSource().sendFailure(Component.literal("Open Dragonborn through Pacts in the Ledger, or use /ascendancy tree and /ascendancy dragon."));
            return 0;
        }));
        root.then(Commands.literal("dragon").then(Commands.argument("action", StringArgumentType.word())
                .suggests((ctx,b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                        java.util.List.of("anchor","chapter","survey","memory","seal","trial","refine","egg","care","call","stay","bond","fly","land","hold","follow","hunt"),b))
                .executes(ctx -> dragon(ctx, "", 0))
                .then(Commands.argument("value", StringArgumentType.word()).executes(ctx -> dragon(ctx, StringArgumentType.getString(ctx,"value"),0))
                        .then(Commands.argument("index", IntegerArgumentType.integer(0,5))
                                .executes(ctx -> dragon(ctx,StringArgumentType.getString(ctx,"value"),IntegerArgumentType.getInteger(ctx,"index")))))));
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
        root.then(Commands.literal("status").executes(ctx -> {
            var p = Progress.load(ctx.getSource().getPlayerOrException());
            tell(ctx.getSource(), "Class: " + (p.primary.isEmpty()?"Unchosen":p.primary) + " | Archetype: " + (p.archetype.isEmpty()?"Unchosen":p.archetype) + " | Secondary: " + (p.secondary.isEmpty()?"None":p.secondary) + " | Points: " + p.points + " | Blood: " + p.blood + "/100 (" + com.bannerclaim.ascendancy.ability.VampireBalance.state(p.blood) + ") | Bloodrush: " + VampireForce.rushing(ctx.getSource().getPlayerOrException()) + " | Carrying: " + VampireForce.carrying(ctx.getSource().getPlayerOrException()) + " | Nodes: " + p.unlocked);
            return 1;
        }));
        root.then(Commands.literal("choose").then(Commands.argument("class", StringArgumentType.word()).suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(ClassCatalog.classes().keySet(), b)).executes(ctx -> {
            var player=ctx.getSource().getPlayerOrException(); var p=Progress.load(player);
            String id=StringArgumentType.getString(ctx,"class");
            if(id.equals(Dragonborn.CLASS)&&p.primary.isBlank()){
                tell(ctx.getSource(), Dragonborn.manage(player,"choose","",0));return 1;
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
            if (Dragonborn.CLASS.equals(p.primary)) {
                var view = Dragonborn.view(ctx.getSource().getPlayerOrException(), p);
                var plate = DragonCodex.CHAPTERS.get(view.chapter());
                tell(ctx.getSource(), plate.title() + " · " + Integer.bitCount(view.evidence()[view.chapter()]) + "/3 field impressions.");
                for (int i=0;i<3;i++) {
                    if ((view.evidence()[view.chapter()] & 1 << i) == 0) tell(ctx.getSource(), plate.surveys().get(i));
                    else tell(ctx.getSource(), i + " · " + plate.fragments().get(i).name() + " · " + plate.fragments().get(i).clue());
                }
                tell(ctx.getSource(), "Use /ascendancy dragon memory " + plate.id() + " at the desk, then /ascendancy dragon seal <three fragment indices>.");
                return 1;
            }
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
                    java.util.stream.Stream.concat(java.util.stream.Stream.concat(java.util.stream.Stream.concat(
                            java.util.stream.Stream.of("feed", "blood_drain", "heart_rupture", "predators_leap", "bloodrush", "monstrous_strength", "mesmerize", "mist_form"),
                            LycanthropeDesign.CATALOGUE.skills().stream().map(LycanthropeDesign.Skill::key)),
                            LichDesign.CATALOGUE.skills().stream().map(LichDesign.Skill::key)),
                            java.util.stream.Stream.concat(com.bannerclaim.ascendancy.client.WheelModel.DRAGON_POWERS.stream(),
                                    java.util.stream.Stream.of(PlaneswalkerCatalog.RIFT_STEP))), b))
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    String ability = StringArgumentType.getString(ctx, "ability");
                    if (PlaneswalkerCatalog.RIFT_STEP.equals(ability)) {
                        return Planeswalker.castRiftStep(player) ? 1 : 0;
                    }
                    if (ability.startsWith("dragon_")) {
                        player.displayClientMessage(Component.literal(Dragonborn.cast(player, ability)), true);
                        return 1;
                    }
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
                var player=ctx.getSource().getPlayerOrException(); Planeswalker.clear(player); Dragonborn.reset(player); Lycanthrope.reset(player); Lich.reset(player); VampireAbilities.clear(player); new Progress().save(player); ProgressSync.send(player);
                tell(ctx.getSource(),"Ascendancy progression reset."); return 1;
            })));
        event.getDispatcher().register(root);
    }

    private static int companionCommand(net.minecraft.commands.CommandSourceStack source,String species,int stage,boolean tame)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        try {
            var player=source.getPlayerOrException();
            tell(source,species==null?Dragonborn.tameCompanion(player):Dragonborn.summonCompanion(player,species,stage,tame));
            return 1;
        } catch (IllegalArgumentException error) {
            source.sendFailure(Component.literal(error.getMessage()));
            return 0;
        }
    }
}
