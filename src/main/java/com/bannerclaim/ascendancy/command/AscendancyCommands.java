package com.bannerclaim.ascendancy.command;

import com.bannerclaim.ascendancy.ClassCatalog;
import com.bannerclaim.ascendancy.ability.VampireAbilities;
import com.bannerclaim.ascendancy.ability.VampireForce;
import com.bannerclaim.ascendancy.ability.DragonbornRuntime;
import com.bannerclaim.ascendancy.progression.DragonbornGraph;
import com.bannerclaim.ascendancy.progression.Progress;
import com.bannerclaim.ascendancy.network.ProgressSync;
import com.bannerclaim.ascendancy.progression.VampireGraph;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class AscendancyCommands {
    private static void tell(net.minecraft.commands.CommandSourceStack s, String message) { s.sendSuccess(() -> Component.literal(message), false); }
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("ascendancy");
        root.then(Commands.literal("status").executes(ctx -> {
            var p = Progress.load(ctx.getSource().getPlayerOrException());
            tell(ctx.getSource(), "Class: " + (p.primary.isEmpty()?"Unchosen":p.primary) + " | Archetype: " + (p.archetype.isEmpty()?"Unchosen":p.archetype) + " | Secondary: " + (p.secondary.isEmpty()?"None":p.secondary) + " | Points: " + p.points + " | Blood: " + p.blood + "/100 (" + com.bannerclaim.ascendancy.ability.VampireBalance.state(p.blood) + ") | Bloodrush: " + VampireForce.rushing(ctx.getSource().getPlayerOrException()) + " | Carrying: " + VampireForce.carrying(ctx.getSource().getPlayerOrException()) + " | Nodes: " + p.unlocked);
            return 1;
        }));
        root.then(Commands.literal("choose").then(Commands.argument("class", StringArgumentType.word()).suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(ClassCatalog.classes().keySet(), b)).executes(ctx -> {
            var player=ctx.getSource().getPlayerOrException(); var p=Progress.load(player);
            String id=StringArgumentType.getString(ctx,"class");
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
        root.then(Commands.literal("dragon")
            .then(Commands.literal("breath").executes(ctx -> {
                var player = ctx.getSource().getPlayerOrException();
                tell(ctx.getSource(), DragonbornRuntime.breath(player));
                return 1;
            }))
            .then(Commands.literal("codex").executes(ctx -> {
                var p = Progress.load(ctx.getSource().getPlayerOrException());
                if (!"dragonborn".equals(p.primary)) {
                    tell(ctx.getSource(), "The Codex opens only for Dragonborn.");
                    return 0;
                }
                tell(ctx.getSource(), "First Wyrm Codex / remembered clues: " + p.dragonDiscoveries);
                for (var node : DragonbornGraph.nodes()) {
                    String state = p.unlocked.contains(node.id()) ? "AWAKENED" :
                        DragonbornGraph.check(p.primary, p.unlocked, p.dragonDiscoveries, p.points, node.id());
                    tell(ctx.getSource(), node.name() + " [" + node.id() + "] / " +
                        (state.isEmpty() ? "READY" : state));
                }
                tell(ctx.getSource(), "Five dragon bloodlines remain sealed pending playable Ascension Trials.");
                return 1;
            })));
        root.then(Commands.literal("tree").executes(ctx -> {
            var p = Progress.load(ctx.getSource().getPlayerOrException());
            if ("dragonborn".equals(p.primary)) {
                tell(ctx.getSource(), "First Wyrm Codex: " + DragonbornGraph.nodes().size() +
                    " server-authored foundation nodes. Open with K.");
                return 1;
            }
            if (!"vampire".equals(p.primary)) { tell(ctx.getSource(), "The authored graph is currently available for Vampire only."); return 0; }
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
                String reason = "vampire".equals(p.primary) && VampireGraph.get(id)!=null ? VampireGraph.check(p,id) :
                    "dragonborn".equals(p.primary) ? DragonbornGraph.check(
                        p.primary, p.unlocked, p.dragonDiscoveries, p.points, id) :
                        "Node locked, unaffordable, already owned, or missing prerequisites.";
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
                    java.util.List.of("feed", "blood_drain", "heart_rupture", "predators_leap", "bloodrush", "monstrous_strength", "mesmerize", "mist_form"), b))
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    String ability = StringArgumentType.getString(ctx, "ability");
                    String result = VampireAbilities.cast(player, ability);
                    tell(ctx.getSource(), result);
                    return 1;
                })));
        root.then(Commands.literal("admin").requires(s -> s.hasPermission(2))
            .then(Commands.literal("grant").then(Commands.argument("points", IntegerArgumentType.integer(1,10000)).executes(ctx -> {
                var player=ctx.getSource().getPlayerOrException(); var p=Progress.load(player);
                int n=IntegerArgumentType.getInteger(ctx,"points"); p.points=Math.min(100000,p.points+n); p.save(player);
                ProgressSync.send(player); tell(ctx.getSource(),"Granted " + n + " points."); return 1;
            })))
            .then(Commands.literal("reset").executes(ctx -> {
                var player=ctx.getSource().getPlayerOrException(); VampireAbilities.clear(player); DragonbornRuntime.clear(player); new Progress().save(player); ProgressSync.send(player);
                tell(ctx.getSource(),"Ascendancy progression reset."); return 1;
            })));
        event.getDispatcher().register(root);
    }
}
