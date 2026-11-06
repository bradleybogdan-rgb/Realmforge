package com.bannerclaim;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Personal combat history is strictly player-caused melee and player-fired
 * projectiles, not pet/soldier damage attributed to an owning player.
 * EnvironmentalResponsibility retains the broader ownership rules for
 * diplomacy, crimes, military actions and environmental consequences. */
final class PersonalCombatDeeds {
    private PersonalCombatDeeds() {}
    static UUID directKiller(DamageSource source) {
        if(source==null)return null;
        Entity direct=source.getDirectEntity();
        Entity attacker=source.getEntity();
        if(direct instanceof ServerPlayer player && !(player instanceof FakePlayer))
            return player.getUUID();
        // A projectile must actually have been fired by the player. Never infer
        // personal kills from a pet's owner or from an arbitrary stored actor UUID.
        if(direct instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer player
                && !(player instanceof FakePlayer))return player.getUUID();
        // Some custom direct damage types supply only an attacker, not a direct
        // entity. Accept those only when no other entity delivered the damage.
        if(direct==null && attacker instanceof ServerPlayer player && !(player instanceof FakePlayer))
            return player.getUUID();
        return null;
    }
}
