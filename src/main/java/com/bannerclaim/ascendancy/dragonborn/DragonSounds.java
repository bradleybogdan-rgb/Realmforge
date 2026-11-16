package com.bannerclaim.ascendancy.dragonborn;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(
   modid = "bannerclaim"
)
public final class DragonSounds {
   static final SoundEvent PLATE = event("plate");
   static final SoundEvent BOND = event("bond");
   static final SoundEvent BREATH = event("breath");
   static final SoundEvent WING = event("wing");
   static final SoundEvent SCALES = event("scales");
   static final SoundEvent CLAW = event("claw");
   static final SoundEvent CALL = event("call");
   static final SoundEvent POISON = event("poison_exhale");
   static final SoundEvent STORM_THUNDER = event("storm_thunder");
   static final SoundEvent GROUND_ELECTROCUTE = event("ground_electrocute");
   static final SoundEvent FOREST_BREATH = event("forest_breath");
   static final SoundEvent CAVE_BREATH = event("cave_breath");
   static final SoundEvent SEA_BREATH = event("sea_breath");
   static final SoundEvent IDLE_GROWL = event("idle_growl");
   static final SoundEvent IDLE_ROAR = event("idle_roar");
   static final SoundEvent WING_FLAP = event("wing_flap");

   @SubscribeEvent
   public static void register(RegisterEvent event) {
      event.register(Registries.SOUND_EVENT, registry -> {
         for (SoundEvent sound : new SoundEvent[]{PLATE, BOND, BREATH, WING, SCALES, CLAW, CALL, POISON, STORM_THUNDER, GROUND_ELECTROCUTE}) {
            registry.register(sound.getLocation(), sound);
         }

         registry.register(FOREST_BREATH.getLocation(), FOREST_BREATH);
         registry.register(CAVE_BREATH.getLocation(), CAVE_BREATH);
         registry.register(SEA_BREATH.getLocation(), SEA_BREATH);
         registry.register(IDLE_GROWL.getLocation(), IDLE_GROWL);
         registry.register(IDLE_ROAR.getLocation(), IDLE_ROAR);
         registry.register(WING_FLAP.getLocation(), WING_FLAP);
      });
   }

   private static SoundEvent event(String name) {
      return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("bannerclaim", "dragonborn." + name));
   }

   private DragonSounds() {
   }
}
