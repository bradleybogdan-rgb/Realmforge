package com.bannerclaim.ascendancy.ability;

/**
 * Standalone deterministic movement rules for early Dragonborn wings.
 * Flight remains a controlled descent: no perpetual hovering or positive vertical acceleration.
 * This is a pre-rig gameplay foundation, not finished dragon flight.
 */
public final class DragonWingPhysics {
    public enum Mode { FOLDED, DEPLOYED, GLIDING, GRIPPING }
    public record Motion(double x, double y, double z) {}
    public record Result(Motion motion, Mode mode, boolean stabilized) {}
    public static final double MAX_HORIZONTAL = 0.65;
    public static final double MAX_DESCENT = -0.18;
    public static final double MIN_DESCENT = -0.075;
    public static final double GRIP_DESCENT = -0.105;
    /** Smooth eight-tick wing unfurling; this also keeps landing protection from being instantaneous. */
    public static double deployment(int ticks) {
        return Math.max(0,Math.min(1,ticks / 8.0));
    }
    /**
     * Conservative stateless entry point. A single frame cannot prove that a
     * gripping descent was controlled before the grip brake was applied.
     * Callers needing grip landing protection must explicitly supply a
     * cross-frame, pre-braking safety decision to the overload below.
     */
    public static Result advanceDeployed(boolean deployed,boolean gliding,boolean gripping,int openTicks,
            double vx,double vy,double vz,double lookX,double lookY,double lookZ) {
        return advanceDeployed(deployed,gliding,gripping,openTicks,
            vx,vy,vz,lookX,lookY,lookZ,false);
    }

    /**
     * @param safeGripEntry true only when the caller has independently tracked
     *        a controlled descent BEFORE grip braking. Never infer it from the
     *        previous frame's post-grip velocity; reset on deployment loss,
     *        re-gripping, teleportation, or an unsafe descent.
     */
    public static Result advanceDeployed(boolean deployed,boolean gliding,boolean gripping,int openTicks,
            double vx,double vy,double vz,double lookX,double lookY,double lookZ,
            boolean safeGripEntry) {
        if(!Double.isFinite(vx)||!Double.isFinite(vy)||!Double.isFinite(vz)
                ||!Double.isFinite(lookX)||!Double.isFinite(lookY)||!Double.isFinite(lookZ))
            return new Result(new Motion(0,0,0),Mode.FOLDED,false);
        Result ideal=advance(deployed,gliding,gripping,vx,vy,vz,lookX,lookY,lookZ);
        if(ideal.mode()==Mode.FOLDED)return ideal;
        // Grip can brake motion immediately, but cannot certify a safe landing
        // until wings are unfolded and descent was already controlled on entry.
        if(ideal.mode()==Mode.GRIPPING)
            return new Result(ideal.motion(),Mode.GRIPPING,openTicks>=8&&safeGripEntry&&vy>=-.22);
        double fraction=deployment(openTicks);
        Motion target=ideal.motion();
        Motion motion=new Motion(vx+(target.x()-vx)*fraction,
            vy+(target.y()-vy)*fraction,vz+(target.z()-vz)*fraction);
        return new Result(motion,ideal.mode(),openTicks>=8&&motion.y()>=-.22);
    }
    private DragonWingPhysics() {}

    public static boolean canDeploy(boolean dragonborn, boolean membranes, boolean grounded,
            boolean liquid, boolean flying, boolean riding, boolean spectator) {
        return dragonborn && membranes && !grounded && !liquid && !flying && !riding && !spectator;
    }

    public static Result advance(boolean deployed, boolean gliding, boolean gripping,
            double vx, double vy, double vz, double lookX, double lookY, double lookZ) {
        if (!Double.isFinite(vx) || !Double.isFinite(vy) || !Double.isFinite(vz)
                || !Double.isFinite(lookX) || !Double.isFinite(lookY) || !Double.isFinite(lookZ))
            return new Result(new Motion(0, 0, 0), Mode.FOLDED, false);
        if (deployed && gripping && vy < 0)
            return new Result(new Motion(vx * 0.65, Math.max(vy, GRIP_DESCENT), vz * 0.65),
                Mode.GRIPPING, false);
        if (!deployed || vy >= -0.015)
            return new Result(new Motion(vx, vy, vz), Mode.FOLDED, false);

        double speed=Math.hypot(vx,vz);
        double down = gliding ? MIN_DESCENT : MAX_DESCENT;
        // Diving accelerates the controlled descent; pitching up reduces fall speed,
        // but never grants perpetual positive lift or creates motion from a standstill.
        double pitch=Math.max(-1,Math.min(1,lookY));
        double desiredY = gliding ? down - Math.max(0,-pitch)*0.12 : down;
        // Approach the aerodynamic target rather than using max(vy,target):
        // max would prevent a level-flying player from actually diving.
        // 35% response allows a controlled dive and smooth pull-out.
        double nextY = vy + (desiredY - vy) * 0.35;
        if (!gliding) return new Result(new Motion(vx*0.985,nextY,vz*0.985),Mode.DEPLOYED,true);

        double lookHorizontal=Math.hypot(lookX,lookZ);
        if (lookHorizontal < 1.0e-5) return new Result(new Motion(vx*0.985,nextY,vz*0.985),Mode.GLIDING,true);
        double thrust=0.012 + Math.max(0,-pitch)*0.016;
        double dx=vx*0.985+(lookX/lookHorizontal)*thrust;
        double dz=vz*0.985+(lookZ/lookHorizontal)*thrust;
        double horizontal=Math.hypot(dx,dz);
        if(horizontal>MAX_HORIZONTAL) {
            dx*=MAX_HORIZONTAL/horizontal; dz*=MAX_HORIZONTAL/horizontal;
        }
        return new Result(new Motion(dx,nextY,dz),Mode.GLIDING,true);
    }
}
