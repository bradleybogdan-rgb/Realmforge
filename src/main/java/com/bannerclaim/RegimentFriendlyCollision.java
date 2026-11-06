package com.bannerclaim;

import net.minecraft.world.entity.Mob;

/** Public bridge for the entity mixin, no global noPhysics toggle. */
public final class RegimentFriendlyCollision {
    private RegimentFriendlyCollision(){}
    public static boolean mayOverlap(Mob a,Mob b){
        return BannerAI.allowFriendlyPassThrough(a,b);
    }
}
