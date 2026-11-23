package com.bannerclaim;

public final class SiegeArenaGeometry {
    private SiegeArenaGeometry() {}
    public static BF9SimulatorLayout.Point battleAt(double x,double z,double dx,double dz,
            int distance,String side,int slot,boolean siege) {
        if (!siege) return BF9SimulatorLayout.battleAt(x,z,dx,dz,distance,side,slot);
        if (slot < 0 || slot >= 10 || (!"near".equals(side) && !"far".equals(side)))
            throw new IllegalArgumentException("Invalid siege army slot");
        int row = slot < 4 ? 0 : slot < 7 ? 1 : 2;
        int index = slot < 4 ? slot : slot < 7 ? slot - 4 : slot - 7;
        double lateral = (index - (slot < 4 ? 1.5 : 1.0));
        boolean defender = "near".equals(side);
        int gx=(int)Math.floor(x+lateral*(defender?13.0:21.0));
        int gz=(int)Math.floor(z+(defender?(-73.0-13.0*row):Math.max(24.0,distance/4.0)+13.0*row));
        return new BF9SimulatorLayout.Point(gx,gz);
    }
}
