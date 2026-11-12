package com.bannerclaim.ascendancy.lich;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid="bannerclaim",bus=EventBusSubscriber.Bus.MOD)
public final class LichSounds {
    static final SoundEvent BIND=event("bind");
    static final SoundEvent BONE=event("bone");
    static final SoundEvent ECHO=event("echo");
    static final SoundEvent INK=event("ink");
    static final SoundEvent RETURN=event("return");
    static final SoundEvent SEAL=event("seal");

    @SubscribeEvent
    public static void register(RegisterEvent event){
        event.register(Registries.SOUND_EVENT,registry->{
            for(SoundEvent sound:new SoundEvent[]{BIND,BONE,ECHO,INK,RETURN,SEAL})registry.register(sound.getLocation(),sound);
        });
    }
    private static SoundEvent event(String name){
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("bannerclaim","lich."+name));
    }
    private LichSounds(){}
}
