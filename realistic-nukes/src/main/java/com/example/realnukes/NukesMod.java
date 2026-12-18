package com.example.realnukes;

import com.example.realnukes.registry.ModBlocks;
import com.example.realnukes.registry.ModEffects;
import com.example.realnukes.registry.ModEntities;
import com.example.realnukes.registry.ModItems;
import com.example.realnukes.registry.ModSounds;
import com.example.realnukes.registry.ModTabs;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(NukesMod.MODID)
public class NukesMod {
    public static final String MODID = "realnukes";

    public NukesMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(bus);
        ModItems.ITEMS.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModSounds.SOUNDS.register(bus);
        ModEffects.EFFECTS.register(bus);
        ModTabs.TABS.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, NukeConfig.SPEC);
    }
}
