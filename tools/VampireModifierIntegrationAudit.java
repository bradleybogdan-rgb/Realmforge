import java.nio.file.Files;
import java.nio.file.Path;

/** Source-level wiring contract for Minecraft-specific work that pure Java cannot link. */
public final class VampireModifierIntegrationAudit {
    private static int checks;
    private static String code(String path)throws Exception{return Files.readString(Path.of(path));}
    private static void yes(boolean condition,String why) {
        checks++;if(!condition)throw new AssertionError(why);
    }
    public static void main(String[] ignored)throws Exception {
        var leap=code("src/main/java/com/bannerclaim/ascendancy/ability/VampireAbilities.java");
        var wall=code("src/main/java/com/bannerclaim/ascendancy/ability/WallLatchRuntime.java");
        var clientWall=code("src/main/java/com/bannerclaim/ascendancy/client/WallLatchClient.java");
        var bat=code("src/main/java/com/bannerclaim/ascendancy/ability/VampireAdvanced.java");
        var clientBat=code("src/main/java/com/bannerclaim/ascendancy/client/BatSwarmClient.java");
        var blood=code("src/main/java/com/bannerclaim/ascendancy/ability/VampireBloodwebRuntime.java");
        var events=code("src/main/java/com/bannerclaim/ascendancy/Ascendancy.java");
        var networking=code("src/main/java/com/bannerclaim/ascendancy/network/ProgressSync.java");
        var design=code("src/main/java/com/bannerclaim/ascendancy/progression/VampireWebDesign.java");
        yes(leap.contains("WallLatchRuntime.onLeaped(player)"),"leap releases grip");
        yes(!wall.contains("REGRIP_AFTER"),"no automatic second jump or regrip timeout");
        yes(!wall.contains("holdTicks("),"wall latch no time limit");
        yes(!clientWall.contains("holdTicks("),"local grip no time limit");
        yes(!clientWall.contains("Math.max(v.y,.39)"),"no free release jump");
        yes(!leap.contains("if (progress.unlocked.contains(\"mod_predators_leap__target_pounce\")) {\n                    LivingEntity target = aimedAt"),"target pounce no homing");
        yes(leap.contains("PINS.put(owner,new Pin("),"target pounce pins actual contact");
        yes(leap.contains("target.setPos(pin.anchor().x"),"pin physically anchors target");
        yes(leap.contains("progress.lastLeapTick=-1000000L"),"rebound resets actual cooldown");
        yes(!blood.contains("player.setDeltaMovement(v.x,.62"),"old rebound bounce removed");
        yes(bat.contains("NIGHT_DIVING.add(player.getUUID())"),"sneak arms server dive");
        yes(bat.contains("BatDivePhysics.step("),"server dive physics active");
        yes(clientBat.contains("BatDivePhysics.step("),"client predicts same dive");
        yes(blood.contains("new BlockParticleOption(ParticleTypes.BLOCK"),"block impact debris");
        yes(blood.contains("BatDiveBurstPayload("),"impact notifies bat scatter");
        yes(clientBat.contains("for(var burst:SCATTERS.entrySet())"),"bat sprite scatter rendered");
        yes(networking.contains("BatDiveBurstPayload.TYPE"),"burst packet is registered");
        yes(bat.contains("BAT_DECOY_UNTIL.put("),"decoy timer set on transformation");
        yes(events.contains("LivingChangeTargetEvent"),"decoy intercepts target acquisition");
        yes(events.contains("VampireAdvanced.decoyUntargetable(player)"),"only decoy windows protected");
        yes(design.contains("Control tertiary ranks extend the hold"),"pin tooltip updated");
        yes(design.contains("No automatic bounce")==false,"unused assertion protection");
        System.out.println("Vampire modifier integration: "+checks+" assertions passed");
    }
}
