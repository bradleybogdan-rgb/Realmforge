package com.bannerclaim.ascendancy.dragonborn;

import dev.lambdaurora.lambdynlights.api.DynamicLightsContext;
import dev.lambdaurora.lambdynlights.api.DynamicLightsInitializer;
import dev.lambdaurora.lambdynlights.api.item.ItemLightSourceManager;

public final class DragonBreathLdlInitializer implements DynamicLightsInitializer {
   public void onInitializeDynamicLights(DynamicLightsContext var1) {
      DragonBreathLightBridge.install(new DragonBreathLdlLighting(var1.dynamicLightBehaviorManager()));
   }

   public void onInitializeDynamicLights(ItemLightSourceManager var1) {
   }
}
