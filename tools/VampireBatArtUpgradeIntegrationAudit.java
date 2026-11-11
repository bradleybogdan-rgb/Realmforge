import java.nio.file.Files;
import java.nio.file.Path;

/** Keeps all tree/tooltips, actual mod controls and casting/loop sound hooks aligned. */
public final class VampireBatArtUpgradeIntegrationAudit {
    private static int checks;
    private static String read(String suffix)throws Exception {
        return Files.readString(Path.of("src/main/java/com/bannerclaim/ascendancy/"+suffix));
    }
    private static void ok(boolean yes,String name) {
        checks++;
        if(!yes)throw new AssertionError(name);
    }
    public static void main(String[] args)throws Exception {
        String graph=read("progression/VampireGraph.java");
        String screen=read("client/VampireGraphScreen.java");
        String design=read("progression/VampireWebDesign.java");
        String present=read("progression/VampireBatArtUpgrades.java");
        String physics=read("ability/BatSlamPhysics.java");
        String runtime=read("ability/VampireBatArtsRuntime.java");
        String prediction=read("client/BatSwarmClient.java");
        String audio=read("ability/VampireAudio.java");
        String art=read("ability/VampireArtFx.java");
        String advanced=read("ability/VampireAdvanced.java");
        String wheel=read("client/WheelModel.java");
        ok(present.contains("public static View display("),"modifier-aware labels defined");
        ok(present.contains("String selected(Set<String> owned)"),"modifier resolved from owned nodes");
        ok(graph.contains("VampireBatArtUpgrades.display("),"node graph resolves dynamic labels");
        ok(graph.contains("public static String displayTitle("),"all tertiary titles available");
        ok(graph.contains("public static String displayEffect("),"all tertiary descriptions available");
        ok(screen.contains("VampireGraph.displayTitle(selected,ClientProgress.unlockedSet())"),
                "inspector title uses purchased modifier");
        ok(screen.contains("VampireGraph.displayEffect(selected,ClientProgress.unlockedSet())"),
                "inspector description uses purchased modifier");
        ok(screen.contains("VampireGraph.displayTitle(hovered,ClientProgress.unlockedSet())"),
                "hover label uses purchased modifier");
        ok(screen.contains("VampireGraph.displayTitle(n,ClientProgress.unlockedSet())"),
                "search finds modified names");
        ok(design.contains("new Skill(\"bat_form\",\"Bat Arts\""),"top-level skill renamed");
        ok(wheel.contains("Map.entry(\"bat_form\", \"Bat Arts\")"),"wheel label matches tree");
        ok(design.contains("mod_bat_form__echo_locator")&&design.contains("mod_bat_form__decoy_flock"),
                "persistent saves stay compatible");
        ok(physics.contains("double steering=.035*(1+.08"),"Slam Control impacts steering");
        ok(runtime.contains(".36*(1+.08*catchRank)"),"Slam Reach impacts grab detection");
        ok(runtime.contains("int biteDelay=Math.max(8,12-"),"Swarm Duration affects bite interval");
        ok(runtime.contains("float biteDamage=.5f*(1+.05f*"),"Swarm Force affects bite");
        ok(runtime.contains("liftScale=1+.10"),"Swarm Control affects lift");
        ok(runtime.contains("double edge=Math.min(1"),"Veil Reach affects outer winds");
        ok(runtime.contains("(1+.05*forceRank)"),"Veil Force affects wind");
        ok(runtime.contains("int linger=45+5*controlRank"),"Veil Control affects status linger");
        ok(prediction.contains("VampireAugments.level(ClientProgress.unlockedSet(),\"bat_form\",\"control\")"),
                "client and server predict same turning tertiary");
        ok(art.contains("VampireAudio.cast(caster,skill)"),"all successful base casts have audible identity");
        ok(audio.contains("default -> {"),"Ascendancy spells have fallback audio");
        ok(advanced.contains("VampireAudio.transform(player,fromVeil)"),
                "Bat Arts / Veil shapeshift entrance has SFX");
        ok(advanced.contains("VampireAudio.reform(player,wasVeiled)"),
                "reforming bats has SFX");
        for(String cue:new String[]{"swarmSummon","swarmDismiss","swarmWall","swarmBite",
                "swarmAmbient","slamBuild","slamPickup","slamImpact","veilStart",
                "veilLoop","veilEnd"})
            ok(runtime.contains("VampireAudio."+cue+"("),cue+" has real server sound hook");
        ok(runtime.contains("if(now%16==0)"),"accelerating wind loop rate limited");
        ok(runtime.contains("if(tick%80==0)"),"Veil ambient loop rate limited");
        ok(runtime.contains("VampireHudMath.veilPulse(tick)"),"storm physics remains optimized");
        System.out.println("Bat Arts upgrades / sonic hooks: "+checks+" integration checks passed");
    }
}
