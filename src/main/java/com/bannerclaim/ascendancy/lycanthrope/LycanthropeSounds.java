package com.bannerclaim.ascendancy.lycanthrope;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "bannerclaim", bus = EventBusSubscriber.Bus.MOD)
public final class LycanthropeSounds {
    static final SoundEvent RITE = event("rite");
    static final SoundEvent SHIFT = event("shift");
    static final SoundEvent HOWL = event("howl");
    static final SoundEvent SPOOR = event("spoor");
    static final SoundEvent CLAW = event("claw");
    static final SoundEvent MARKER = event("marker");

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.SOUND_EVENT, registry -> {
            for (SoundEvent sound : new SoundEvent[]{RITE, SHIFT, HOWL, SPOOR, CLAW, MARKER}) {
                registry.register(sound.getLocation(), sound);
            }
        });
    }

    private static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("bannerclaim", "lycanthrope." + name));
    }

    private LycanthropeSounds() {}
}
