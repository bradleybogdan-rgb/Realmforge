package com.bannerclaim.ascendancy.dragonborn;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Body-relative posing for the exported rig, in Blender's Z-up basis. */
final class HatchlingPose {
    static final int BONE_COUNT = 24;
    static final int HATCH = 1, FEED = 2, GREET = 3;
    private static final float TAU = (float)(2 * Math.PI);

    record Frame(float time, float cycle, float pace, float turn, float acceleration, float look, float pitch,
                 float rest, float air, float swim, float land, float hurt, float down, int action, float actionAge) {}

    final Matrix4f[] transforms = new Matrix4f[BONE_COUNT];
    private final DragonJoint[] bones;
    private final Quaternionf[] rotation = new Quaternionf[BONE_COUNT];
    private final Matrix4f inverse = new Matrix4f();
    private final Vector3f root = new Vector3f();
    private final Vector3f target = new Vector3f();
    private final Vector3f first = new Vector3f(), second = new Vector3f();
    private final Vector3f direction = new Vector3f(), bend = new Vector3f(), knee = new Vector3f();
    private final Quaternionf worldUpper = new Quaternionf(), worldLower = new Quaternionf();

    HatchlingPose(DragonJoint[] bones) {
        this.bones = bones;
        for (int i = 0; i < BONE_COUNT; i++) {
            transforms[i] = new Matrix4f();
            rotation[i] = new Quaternionf();
        }
    }

    void evaluate(Frame f) {
        float t = f.time * .05f, pace = f.pace, rest = f.rest, air = f.air, swim = f.swim;
        float crouch = smooth(rest/.85f);
        float headRest = smooth((rest-.10f)/.90f);
        float wingRest = smooth((rest-.19f)/.81f);
        float swing = sin(f.cycle * TAU);
        float step = cos(f.cycle * TAU * 2);
        float breath = (1-rest)*sin(t*3.6f) + rest*sin(t*2.45f);
        float alert = (1-rest) * (1-pace) * (1-air) * (1-swim);
        float drift = bell((t % 17f) / 17f, .55f, .105f) * alert;
        float hatch = f.action == HATCH ? 1 - smooth(f.actionAge / 33f) : 0;
        float feed = f.action == FEED ? bell(f.actionAge, 12, 12) : 0;
        float chew = f.action == FEED ? window(f.actionAge, 7, 29, 4) * (.5f + .5f*sin(f.actionAge * 1.75f)) : 0;
        float greet = f.action == GREET ? bell(f.actionAge, 8, 8) : 0;
        float shake = alert * bell(t % 29f, 14.4f, .85f) * sin(t * 19f);
        float hurt = f.hurt, dead = f.down;
        float turn = f.turn * (1-rest);
        root.set(.018f*swing*pace - .028f*turn, -.025f*pace - .031f*f.acceleration + .019f*f.land,
                .011f*step*pace + .007f*breath - .020f*pace - .23f*crouch - .085f*f.land - .08f*hatch
                        + .035f*greet + .03f*swim - .27f*dead);
        pose(0, .034f*step*pace + .125f*crouch + .14f*feed + .18f*hatch + .10f*f.land
                        - .09f*air + .08f*f.acceleration - .07f*greet,
                .035f*swing*pace - .18f*turn + .92f*dead, .10f*turn + .022f*shake);
        inverse.set(transforms[0]).invert();

        pose(1, .43f*headRest + .35f*feed + .27f*hatch + .17f*drift + .09f*hurt + .10f*dead - .13f*greet,
                .028f*swing*pace + .04f*turn, .16f*f.look - .19f*turn + .06f*drift);
        pose(2, .28f*headRest + .31f*feed + .14f*hatch - .10f*f.pitch + .13f*hurt - .17f*greet,
                .11f*shake + .07f*dead, .30f*f.look - .16f*turn + .13f*drift);
        pose(3, -.48f*headRest - .25f*feed + .13f*f.pitch - .032f*step*pace + .07f*chew + .10f*greet,
                .13f*shake + .12f*hurt - .17f*dead, .47f*f.look + .05f*turn + .09f*drift);
        pose(4, .07f*chew + .038f*greet + .018f*breath*alert, 0, 0);

        for (int i = 5; i <= 7; i++) {
            float delay = (i-5) * .62f;
            pose(i, .037f*sin(t*3.5f-delay) + .065f*f.land - .045f*rest,
                    .06f*rest*delay,
                    (.052f + .11f*pace)*sin(f.cycle*TAU - delay) + .19f*turn
                            + .16f*greet*sin(t*16-delay) + .25f*rest);
        }

        for (int side = 0; side < 2; side++) {
            int index = 8 + side*8;
            float sign = side == 0 ? 1 : -1;
            leg(index, f, sign, false, hatch);
            leg(index+3, f, sign, true, hatch);
            float wingPulse = .07f*sin(t*3.9f + side*.8f) + .057f*pace*sin(f.cycle*TAU+.63f);
            float flare = .35f*air + .32f*f.land + .24f*greet + .19f*hurt;
            float fold = .62f*wingRest + .24f*hatch + .2f*dead;
            pose(index+6, .04f*breath + .15f*shake,
                    sign*(wingPulse + .68f*wingRest + .18f*hatch + .20f*dead - flare*.73f + .17f*turn*sign + .15f*swim),
                    sign*(fold + .08f*pace + .08f*swim - .14f*flare));
            pose(index+7, .023f*breath,
                    sign*(wingPulse*.8f + .16f*wingRest + .10f*hurt + .14f*swim),
                    sign*(.18f*wingRest + .25f*hatch + .11f*dead - .13f*flare));
        }
    }

    private void leg(int i, Frame f, float side, boolean hind, float hatch) {
        Vector3f hip = bones[i].pivot(), joint = bones[i+1].pivot(), ankle = bones[i+2].pivot();
        float phase = fract(f.cycle + (side > 0 ? 0 : .5f) + (hind ? .43f : 0));
        float planted = .66f - .16f*smooth((f.pace-.55f)*2.2f);
        float stride = (.32f + .26f*f.pace)*planted * smooth(f.pace/.41f) * (hind ? .96f : 1.03f);
        float rise = 0, push;
        if (phase < planted) push = stride * (phase/planted - .5f);
        else {
            float travel = (phase-planted)/(1-planted);
            push = stride*(.5f-smooth(travel));
            rise = (.063f + .03f*f.pace)*f.pace*sin(travel*(float)Math.PI);
        }
        float pivot = f.turn * side;
        float paddle = f.swim * sin(f.time * .46f + (hind ? 2 : 0) + side);
        target.set(ankle.x + side*(.033f*f.rest + .020f*f.land) + .027f*f.turn,
                ankle.y + push + .068f*pivot + (hind ? 0 : .064f*f.pace) + (hind ? .011f : -.076f)*f.rest
                        + f.air*(hind ? .028f : .041f) + .058f*paddle,
                ankle.z + rise + .104f*f.air + .04f*f.swim + .047f*hatch + .04f*f.down);
        inverse.transformPosition(target);
        first.set(joint).sub(hip);
        second.set(ankle).sub(joint);
        float len1 = first.length(), len2 = second.length();
        direction.set(target).sub(hip);
        float length = Math.clamp(direction.length(), Math.abs(len1-len2)+.001f, len1+len2-.001f);
        direction.normalize();
        // Keep the authored elbow/knee plane as the foot moves across the ground.
        bend.set(first).fma(-first.dot(direction), direction);
        if (bend.lengthSquared() < .000001f) bend.set(0, hind ? -1 : 1, 0).fma(hind ? direction.y : -direction.y, direction);
        bend.normalize();
        float along = (len1*len1 - len2*len2 + length*length)/(2*length);
        knee.set(direction).mul(along).fma((float)Math.sqrt(Math.max(0, len1*len1 - along*along)), bend);
        worldUpper.rotationTo(first, knee);
        worldLower.rotationTo(second, direction.mul(length).sub(knee));
        rotation[i].set(worldUpper);
        apply(i);
        rotation[i+1].set(worldUpper).invert().mul(worldLower);
        apply(i+1);
        // The ankle cancels hip roll during stance so weight stays on the sole.
        rotation[i+2].set(rotation[0]).mul(worldLower).invert()
                .rotateX(-rise*2.5f + .24f*f.air + .14f*paddle + .12f*f.rest);
        apply(i+2);
    }

    private void pose(int i, float x, float y, float z) {
        rotation[i].rotationXYZ(x,y,z);
        apply(i);
    }

    private void apply(int i) {
        var bone = bones[i];
        var point = bone.pivot();
        Matrix4f transform = transforms[i];
        if (bone.parent() < 0) transform.translation(root);
        else transform.set(transforms[bone.parent()]);
        transform.translate(point).rotate(rotation[i]).translate(-point.x,-point.y,-point.z);
    }

    static float smooth(float x) { x = Math.clamp(x,0,1); return x*x*(3-2*x); }
    private static float bell(float x, float center, float radius) { return smooth(1-Math.abs(x-center)/radius); }
    private static float window(float x, float low, float high, float fade) { return smooth((x-low)/fade)*smooth((high-x)/fade); }
    private static float fract(float x) { return x-(float)Math.floor(x); }
    private static float sin(float x) { return (float)Math.sin(x); }
    private static float cos(float x) { return (float)Math.cos(x); }
}
