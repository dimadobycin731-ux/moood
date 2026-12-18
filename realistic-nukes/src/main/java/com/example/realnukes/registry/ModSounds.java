package com.example.realnukes.registry;

import com.example.realnukes.NukesMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, NukesMod.MODID);

    public static final RegistryObject<SoundEvent> BLAST = reg("blast");
    public static final RegistryObject<SoundEvent> BEEP = reg("beep");
    public static final RegistryObject<SoundEvent> GEIGER = reg("geiger");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(NukesMod.MODID, name)));
    }

    private ModSounds() {}
}
