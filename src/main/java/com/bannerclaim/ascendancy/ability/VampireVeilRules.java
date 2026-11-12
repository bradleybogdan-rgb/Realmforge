package com.bannerclaim.ascendancy.ability;

/** The 2x2-chunk Veil sanctuary: 32 x 32 horizontal blocks and 20 tall.
 * This is intentionally the same square area used by the vortex debuffs.
 * Running or flying outside ends only the disguise, never the persistent storm.
 */
public final class VampireVeilRules {
    public static final double HALF_WIDTH=16.0;
    public static final double HALF_HEIGHT=10.0;

    public static boolean within(double x,double y,double z,
                                 double centerX,double centerY,double centerZ) {
        return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
                &&Double.isFinite(centerX)&&Double.isFinite(centerY)&&Double.isFinite(centerZ)
                &&Math.abs(x-centerX)<=HALF_WIDTH
                &&Math.abs(z-centerZ)<=HALF_WIDTH
                &&Math.abs(y-centerY)<=HALF_HEIGHT;
    }

    /** Reentering bat form does not charge blood, consume a cooldown, or restart the storm. */
    public static boolean toggleAllowed(boolean sameDimension,boolean alive,
                                        int remainingTicks,boolean insideArea) {
        return sameDimension&&alive&&remainingTicks>0&&insideArea;
    }
    private VampireVeilRules(){}
}
