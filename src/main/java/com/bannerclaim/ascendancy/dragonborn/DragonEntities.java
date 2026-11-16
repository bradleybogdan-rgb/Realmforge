package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DragonEntities {
   private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.<EntityType<?>>create(Registries.ENTITY_TYPE, "bannerclaim");
   private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.<ParticleType<?>>create(Registries.PARTICLE_TYPE, "bannerclaim");
   static final DeferredHolder<ParticleType<?>, SimpleParticleType> BREATH_PLUME = PARTICLES.<SimpleParticleType>register(
      "dragon_breath_plume", () -> new SimpleParticleType(true)
   );
   public static final DeferredHolder<EntityType<?>, EntityType<DragonCompanion>> COMPANION = ENTITIES.<EntityType<DragonCompanion>>register(
      "recreated_dragon",
      () -> Builder.<DragonCompanion>of(DragonSurvivalBridge::create, MobCategory.CREATURE)
            .sized(4.05F, 4.5F)
            .clientTrackingRange(8)
            .build("bannerclaim:recreated_dragon")
   );

   public static void register(IEventBus bus) {
      ENTITIES.register(bus);
      PARTICLES.register(bus);
      bus.addListener(DragonEntities::attributes);
   }

   private static void attributes(EntityAttributeCreationEvent event) {
      event.put(COMPANION.get(), DragonCompanion.attributes().build());
   }

   private DragonEntities() {
   }
}
