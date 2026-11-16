package com.bannerclaim.ascendancy.dragonborn;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;

final class HatchlingRenderer {
    private static final WeakHashMap<DragonCompanion, Motion> MOTIONS = new WeakHashMap<>();
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("bannerclaim", "dragonborn/hatchling/hatchling.rfm");
    private static final RenderType LAYER = RenderType.entityCutoutNoCull(
            ResourceLocation.fromNamespaceAndPath("bannerclaim", "dragonborn/hatchling/hatchling.png"));
    private static DragonMesh mesh;
    private static HatchlingPose rig;

    static void reload(ResourceManager manager) {
        try {
            mesh = DragonMesh.load(manager.open(MODEL), HatchlingPose.BONE_COUNT);
            rig = new HatchlingPose(mesh.joints);
        } catch (IOException problem) {
            LogUtils.getLogger().error("Unable to load the Dragonborn hatchling rig", problem);
            mesh = null;
        }
        MOTIONS.clear();
    }

    static boolean draw(DragonCompanion dragon, PoseStack pose, MultiBufferSource out, int light, float partial) {
        if (mesh == null) return false;
        float time = dragon.tickCount + partial;
        float yaw = Mth.rotLerp(partial, dragon.yBodyRotO, dragon.yBodyRot);
        float head = Mth.rotLerp(partial, dragon.yHeadRotO, dragon.yHeadRot);
        Motion motion = MOTIONS.computeIfAbsent(dragon, key -> new Motion());
        HatchlingPose.Frame frame = motion.sample(dragon, time, yaw, head);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-motion.facing));
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        float growth = frame.action() == HatchlingPose.HATCH ? .78f + .12f * HatchlingPose.smooth(frame.actionAge()/18) : .90f;
        pose.scale(growth, growth, growth);
        rig.evaluate(frame);
        mesh.draw(pose.last(), out.getBuffer(LAYER), light,
                OverlayTexture.pack(0, OverlayTexture.v(dragon.hurtTime > 0 || dragon.deathTime > 0)), rig.transforms);
        pose.popPose();
        return true;
    }

    private static final class Motion {
        float lastTime = -1000, facing, lastYaw, pace, turn, acceleration, rest, cycle, air, swim, land;
        boolean grounded;
        double x, z;

        HatchlingPose.Frame sample(DragonCompanion dragon, float time, float yaw, float head) {
            boolean wet = dragon.isInWater();
            boolean onGround = dragon.onGround() || wet;
            double px = Mth.lerp(time - dragon.tickCount, dragon.xo, dragon.getX());
            double pz = Mth.lerp(time - dragon.tickCount, dragon.zo, dragon.getZ());
            float dt = time - lastTime;
            if (dt > 5 || dt < 0 || Math.abs(px-x)+Math.abs(pz-z) > 2) {
                facing = lastYaw = yaw;
                grounded = onGround;
                rest = dragon.hatchlingResting() ? 1 : 0;
                x = px; z = pz;
                dt = 0;
            }
            if (dt > .0001f) {
                float distance = (float)Math.hypot(px-x, pz-z);
                float angularSpeed = Mth.wrapDegrees(yaw-lastYaw) / dt;
                float intendedTurn = Math.clamp(angularSpeed*.085f, -1, 1);
                turn = approach(turn, intendedTurn, .28f, dt);
                facing = Mth.rotLerp(response(.40f, dt), facing, yaw);
                float desiredPace = onGround && !wet ? Math.clamp(distance/dt/.20f + Math.abs(turn)*.31f, 0, 1) : 0;
                float oldPace = pace;
                pace = approach(pace, desiredPace, desiredPace > pace ? .23f : .15f, dt);
                acceleration = approach(acceleration, Math.clamp((pace-oldPace)*4/dt, -1, 1), .21f, dt);
                rest = approach(rest, dragon.hatchlingResting() && onGround && desiredPace < .10f ? 1 : 0, .105f, dt);
                cycle += distance / (.32f + .26f*pace) + dt*(Math.abs(turn)*.055f + pace*.021f);
                air = approach(air, onGround ? 0 : 1, .24f, dt);
                swim = approach(swim, wet ? 1 : 0, .28f, dt);
                if (onGround && !grounded && !wet) land = Math.max(land, air);
                else land = approach(land, 0, .24f, dt);
            }
            lastTime = time;
            lastYaw = yaw;
            x = px; z = pz;
            grounded = onGround;
            int signal = dragon.hatchlingSignal();
            float actionAge = dragon.hatchlingActionAge() + (time-dragon.tickCount);
            int action = actionAge < 36 ? signal & 7 : 0;
            float down = HatchlingPose.smooth((dragon.deathTime + (time-dragon.tickCount))/14f);
            if (dragon.deathTime == 0) down = 0;
            return new HatchlingPose.Frame(time, cycle, pace*(1-down), turn, acceleration,
                    Math.clamp(Mth.wrapDegrees(facing-head) / 55f, -.88f, .88f),
                    Math.clamp(-dragon.getXRot() / 45f, -1, 1), rest*(1-down), air, swim, land,
                    HatchlingPose.smooth(dragon.hurtTime / 10f), down, action, actionAge);
        }

        private static float approach(float from, float to, float rate, float dt) {
            return Mth.lerp(response(rate, dt), from, to);
        }

        private static float response(float rate, float dt) { return 1 - (float)Math.pow(1-rate,dt); }
    }

    private HatchlingRenderer() {}
}
