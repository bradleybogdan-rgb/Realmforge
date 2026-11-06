package com.bannerclaim;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.minecraft.tags.DamageTypeTags;

/** Projectile damage uses its real shooter; unrelated nearby archers grant no bonus. */
@EventBusSubscriber(modid=BannerClaim.MODID)
public final class HeroCombatEvents {
    @SubscribeEvent public static void rangedDamage(LivingIncomingDamageEvent event){
        var shooter=event.getSource().getEntity();
        // Virtual dice incur -2 per abandoned Battlefield. Physical troops
        // retain their normal attack animations, but their outgoing damage
        // suffers a corresponding capped cohesion disadvantage.
        if(shooter!=null&&!event.getEntity().level().isClientSide()&&shooter.getServer()!=null){
            int stacks=PatrolManager.physicalDisorganization(shooter.getServer(),shooter);
            if(stacks>0)event.setAmount((float)(event.getAmount()*Math.max(.25,1-.08*stacks)));
        }
        if(!event.getEntity().level().isClientSide()&&shooter!=null
            &&event.getSource().is(DamageTypeTags.IS_PROJECTILE)
            &&shooter.getPersistentData().getBoolean("BannerClaimSharpshooter"))event.setAmount(event.getAmount()+2);
        if(!event.getEntity().level().isClientSide()&&shooter!=null
            &&shooter.getPersistentData().getBoolean("BannerClaimSiegebreaker")
            &&!event.getEntity().getPersistentData().getString("BannerClaimNpcGarrison").isEmpty())event.setAmount(event.getAmount()+2);
    }
    private HeroCombatEvents(){}
}
