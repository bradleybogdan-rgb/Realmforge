import java.nio.file.Files;
import java.nio.file.Path;

/** Source-wiring checks for Minecraft-only HUD GUI and server packets. */
public final class VampireHudIntegrationAudit {
    private static int checks;
    private static void check(boolean condition,String message) {
        checks++;if(!condition)throw new AssertionError(message);
    }
    private static String read(String name)throws Exception {
        return Files.readString(Path.of("src/main/java/com/bannerclaim/ascendancy/"+name));
    }
    public static void main(String[] args)throws Exception {
        String runtime=read("ability/VampireBatArtsRuntime.java");
        String sender=read("ability/VampireAbilityHudServer.java");
        String payload=read("network/VampireAbilityHudPayload.java");
        String network=read("network/ProgressSync.java");
        String events=read("Ascendancy.java");
        String gui=read("client/VampireAbilityHudClient.java");
        String wheel=read("client/UnifiedWheelClient.java");
        String progress=read("client/ClientProgress.java");
        int veil=runtime.indexOf("private static void tickVeil(");
        check(veil>=0,"Veil controller present");
        String body=runtime.substring(veil);
        int gated=body.indexOf("if(VampireHudMath.veilPulse(tick))");
        check(gated>=0,"Veil effect uses fifth-tick cadence");
        check(body.indexOf("getEntitiesOfClass(",gated)>gated,"entity search occurs only in gated pulse");
        check(body.contains("double strength=(.48+.24")
                &&body.contains("(1+.05*forceRank)"),"strong 5-tick gusts respect Force ranks");
        check(body.contains("MobEffects.BLINDNESS")&&body.contains("MobEffects.MOVEMENT_SLOWDOWN,linger,1")
                &&body.contains("int linger=45+5*controlRank"),
                "Blindness and Slowness II retained with Control extension");
        check(runtime.contains("public static Meter meter("),"mode and time read from real server state");
        check(runtime.contains("new Meter((byte)1,remaining,total"),"live Slam meter");
        check(runtime.contains("new Meter((byte)2,0,0"),"live Swarm meter");
        check(runtime.contains("new Meter((byte)3,remaining,total"),"live Veil meter");
        check(sender.contains("progress.signatureCooldowns.forEach"),"persisted ability cooldowns used");
        check(sender.contains("progress.lastLeapTick")&&sender.contains("progress.lastMistTick")
                &&sender.contains("progress.lastMesmerizeTick"),"legacy cooldowns included");
        check(sender.contains("VampireAdvancedBalance.get(id)"),"advanced cooldown uses real power catalog");
        check(sender.contains("VampireHudMath.remaining("),"server counts actual time left");
        check(payload.contains("record VampireAbilityHudPayload"),"packet record declared");
        check(payload.contains("size<0||size>12"),"bounded cooldown payload");
        check(network.contains("VampireAbilityHudPayload.TYPE"),"HUD S2C packet registered");
        check(network.contains("VampireAbilityHudServer.send(player)"),"immediate cast sync");
        check(events.contains("player.tickCount%10==0"),"server periodic HUD refresh");
        check(events.contains("VampireAbilityHudServer.tick(player)"),"server heartbeat samples HUD");
        check(sender.contains("if(\"vampire\".equals(progress.primary))send(player,progress)"),
                "heartbeat does not spam non-Vampire clients");
        check(progress.contains("VampireAbilityHudClient.clear()"),"HUD clears on disconnect");
        check(gui.contains("registerAboveAll("),"HUD registered as GUI overlay");
        check(gui.contains("g.guiHeight()-56"),"ability bar just above XP");
        check(gui.contains("state.swarmCount()*12"),"Swarm shows bats rather than just units");
        check(gui.contains("VampireHudMath.width("),"Slam and Veil drain proportionally");
        check(gui.contains("VampireHudMath.segments("),"segmented Swarm capacity");
        check(gui.contains("selectedVampireAbility()"),"selected ability cooldown visually highlighted");
        check(gui.contains("ticksSinceUpdate(")&&gui.contains("elapsed>35"),
                "client interpolation expires on missing server updates");
        check(gui.contains("mc.options.hideGui")&&gui.contains("mc.screen!=null"),
                "respects vanilla HUD visibility and GUI state");
        check(wheel.contains("public static String selectedVampireAbility()"),
                "wheel reveals only selected class ability to HUD");
        System.out.println("Vampire HUD integration audit: "+checks+" source checks passed");
    }
}
