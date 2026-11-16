import java.nio.file.Files;
import java.nio.file.Path;

/** NeoForge-only Veil lifecycle wiring and tree titles verified as source contracts. */
public final class VampireVeilIntegrationAudit {
    private static int checks;
    private static void yes(boolean test,String reason){
        checks++;
        if(!test)throw new AssertionError(reason);
    }
    private static String code(String file)throws Exception{
        return Files.readString(Path.of("src/main/java/com/bannerclaim/ascendancy/"+file)).replace("\r\n","\n");
    }
    public static void main(String[] args)throws Exception{
        var advanced=code("ability/VampireAdvanced.java");
        var arts=code("ability/VampireBatArtsRuntime.java");
        var design=code("progression/VampireWebDesign.java");
        var graph=code("progression/VampireGraph.java");
        var wheel=code("client/WheelModel.java");
        var flight=code("client/BatSwarmClient.java");
        var hud=code("ability/VampireAbilityHudServer.java");
        yes(design.contains("new Skill(\"bat_form\",\"Bat Arts\""),"tree primary skill renamed");
        for(String name:new String[]{"Slam","Swarm","Veil","Bat Art Recovery",
                "Blood Offering","Flock Multitude","Storm Longevity","Slam Cataclysm","Swarm Uplift"})
            yes(design.contains("\""+name+"\""),"tree nodes renamed: "+name);
        yes(wheel.contains("Map.entry(\"bat_form\", \"Bat Arts\")"),"wheel name aligns with tree");
        yes(graph.contains("modifier.title()")&&graph.contains("family.title()"),
                "server tree uses current label definitions");
        yes(advanced.contains("VEIL_BATS.add(player.getUUID())"),"new form marked Veil-owned");
        yes(advanced.contains("private static void enterBat("),"shared transformation visuals");
        yes(advanced.contains("new com.bannerclaim.ascendancy.network.BatFormStatePayload("),
                "multiplayer state packet preserved");
        yes(advanced.contains("enterBat(player,VampireBatArtsRuntime.veilRemaining(player),true)"),
                "first Veil cast transforms to bats for storm lifetime");
        yes(advanced.contains("if(!VampireBatArtsRuntime.insideVeil(player))"),
                "outside Veil recast cannot reenter form");
        yes(advanced.contains("enterBat(player,remaining,true)"),
                "recast toggles bat form for remaining duration");
        yes(advanced.contains("boolean veiled=VEIL_BATS.contains(player.getUUID())"),
                "recast in bat form returns to human without ending storm");
        int free=advanced.indexOf("if(\"bat_form\".equals(id)&&VampireBatArtsRuntime.hasVeil(player))");
        int cooldown=advanced.indexOf("VampireAdvancedBalance.ready(now,");
        yes(free>=0&&cooldown>free,"free toggles processed before cooldown and blood checks");
        int toggleBlock=advanced.indexOf("if(\"bat_form\".equals(id)&&BAT_SHAPES.containsKey");
        yes(toggleBlock>=0&&toggleBlock<cooldown,"human-form toggles bypass cooldown");
        yes(advanced.contains("!VEIL_BATS.contains(player.getUUID())\n                        &&!VampireBatArtsRuntime.slamming("),
                "Sneak/ground never cancels Veil transformation");
        yes(advanced.contains("VEIL_BATS.remove(player.getUUID())"),"Veil ownership cleared on reversion");
        yes(arts.contains("public static boolean insideVeil("),"server validates area");
        yes(arts.contains("VampireVeilRules.toggleAllowed("),"server validates dimension/time and life");
        yes(arts.contains("VampireVeilRules.within("),"area uses same 32x32 geometry");
        yes(arts.contains("if(!insideVeil(p))VampireAdvanced.stopVeilBat(p)"),
                "leaving storm automatically reforms human");
        yes(arts.contains("if(veil!=null) {\n            // Only the disguise ends"),
                "storm expiry triggers cleanup");
        yes(arts.contains("VampireAdvanced.stopVeilBat(p);"),"storm removal ends Veil's disguise");
        yes(arts.contains("tickVeil(p,veil)"),"persistent storm keeps ticking through human form");
        yes(arts.contains("VampireHudMath.veilPulse(tick)"),"5-tick optimized gusts preserved");
        yes(arts.contains("liftScale"),"Swarm Uplift tertiary has actual behavior");
        yes(flight.contains("BatFormStatePayload"),"painted swarm visuals remain on original atlas");
        yes(hud.contains("VampireBatArtsRuntime.meter"),"Veil HUD timer remains independent of disguise");
        System.out.println("Vampire Veil toggle / tree audit: "+checks+" source assertions passed");
    }
}
