import java.nio.file.Files;
import java.nio.file.Path;

/** Minecraft-source wiring audit for the three exclusive Bat Form modifiers. */
public final class VampireModifierIntegrationAudit {
    private static int checks;
    private static String code(String p)throws Exception {return Files.readString(Path.of(p));}
    private static void ok(boolean yes,String why) {
        checks++;if(!yes)throw new AssertionError(why);
    }
    public static void main(String[] args)throws Exception {
        String base="src/main/java/com/bannerclaim/ascendancy/";
        String v=code(base+"ability/VampireAdvanced.java");
        String physics=code(base+"ability/BatSlamPhysics.java");
        String runtime=code(base+"ability/VampireBatArtsRuntime.java");
        String render=code(base+"client/BatArtsClient.java");
        String fly=code(base+"client/BatSwarmClient.java");
        String net=code(base+"network/ProgressSync.java");
        String payload=code(base+"network/BatArtsVisualPayload.java");
        String blood=code(base+"ability/VampireBloodwebRuntime.java");
        String desc=code(base+"progression/VampireWebDesign.java");
        String leap=code(base+"ability/VampireAbilities.java");
        String wall=code(base+"ability/WallLatchRuntime.java");
        ok(leap.contains("WallLatchRuntime.onLeaped(player)"),"Leap releases Wall Latch");
        ok(!wall.contains("holdTicks("),"Wall Latch indefinite");
        ok(leap.contains("PINS.put(owner,new Pin("),"Target Pounce collision pin intact");
        ok(leap.contains("progress.lastLeapTick=-1000000L"),"Rebound cooldown reset intact");
        ok(v.contains("VampireBatArtsRuntime.summon(player,p)"),"Swarm casting branch");
        ok(v.contains("VampireBatArtsRuntime.veil(player,p)"),"Veil casting branch");
        ok(v.contains("VampireBatArtsRuntime.tickSlam(player,climb,yaw)"),"Slam server stepping");
        ok(v.contains("VampireBatArtsRuntime.tick(player)"),"Swarm and Veil tick while not transformed");
        ok(!v.contains("NIGHT_DIVING.add("),"old straight-down Dive removed");
        ok(runtime.contains("BatSlamPhysics.step("),"Slam uses inertia model");
        ok(runtime.contains("slam.caught.add(new Captive("),"physical fly-through pickup");
        ok(runtime.contains("moveCaptives(p,slam)"),"captives travel with caster");
        ok(runtime.contains("restore(c)"),"captives restored before launch");
        ok(runtime.contains("BatSlamPhysics.shock("),"speed transfers to shock");
        ok(runtime.contains("BatArtsVisualPayload("),"swarm positions server-authored");
        ok(runtime.contains("group.point=moveFlock(p,group.point,goal,wall)")
                &&runtime.contains("private static Vec3 moveFlock(")
                &&runtime.contains("noCollision(owner"),
                "flocks use collision-aware steering toward target");
        ok(runtime.contains("p.heal(.45f)"),"flock attacks heal master");
        ok(runtime.contains("quarry.push("),"swarm lift physics exists");
        ok(runtime.contains("p.isShiftKeyDown()"),"Sneak triggers flock wall");
        ok(runtime.contains("new AABB(c,c).inflate(16,10,16)"),"Veil fills 32x32 area");
        ok(runtime.contains("MobEffects.BLINDNESS")&&runtime.contains("MobEffects.MOVEMENT_SLOWDOWN"),
                "Veil blindness and Slowness II");
        ok(runtime.contains("entity.push(")&&runtime.contains("VampireHudMath.veilPulse(tick)"),
                "Veil applies stronger gusts at the optimized five-tick interval");
        ok(render.contains("i<72"),"72 animated Veil bat sprites");
        ok(render.contains("i<12"),"12 animated bats per tame flock");
        ok(render.contains("pose==1"),"defensive wall has own formation");
        ok(fly.contains("BatSlamPhysics.step("),"Slam predicted locally");
        ok(payload.contains("record BatArtsVisualPayload"),"custom visual transport");
        ok(net.contains("BatArtsVisualPayload.TYPE"),"network registration");
        ok(blood.contains("mod_bat_form__echo_locator")&&blood.contains("mod_bat_form__decoy_flock"),
                "modifier hooks still recognized");
        ok(desc.contains("Flock Multitude")&&desc.contains("Storm Longevity")
                &&desc.contains("Swarm Uplift")&&desc.contains("Slam Cataclysm"),
                "renamed tertiary descriptions match current behavior");
        ok(physics.contains("BASE_BOOST_TICKS = 60"),"Slam starts at 3 seconds");
        System.out.println("Vampire three-art integration audit: "+checks+" checks passed");
    }
}
