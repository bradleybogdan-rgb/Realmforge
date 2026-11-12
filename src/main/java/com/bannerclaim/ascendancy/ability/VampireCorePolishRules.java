package com.bannerclaim.ascendancy.ability;

/** Pure math for combat damage and wounded-target tests; does not touch the game world. */
public final class VampireCorePolishRules {
    private VampireCorePolishRules() {}
    public static boolean isWounded(float health,float maximum){
        return Float.isFinite(health)&&Float.isFinite(maximum)
                &&maximum>0&&health>0&&health<maximum*.90f;
    }
    public static float guardedDamage(float damage,boolean braced){
        if(!Float.isFinite(damage)||damage<=0)return damage;
        return braced?damage*.60f:damage;
    }
}
