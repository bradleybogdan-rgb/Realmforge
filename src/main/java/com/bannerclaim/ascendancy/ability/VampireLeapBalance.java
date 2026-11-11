package com.bannerclaim.ascendancy.ability;

/** Pure combat rules for the small server-authoritative Predator's Leap landing shock. */
public final class VampireLeapBalance {
    public static float impactDamage(boolean targeted, boolean apex) {
        return 2.5F + (targeted ? 1.0F : 0.0F) + (apex ? 0.5F : 0.0F);
    }
    public static boolean readyToLand(long now, long started, boolean onGround) {
        return onGround && now - started >= 5 && now - started <= 60;
    }
    private VampireLeapBalance() { }
}
