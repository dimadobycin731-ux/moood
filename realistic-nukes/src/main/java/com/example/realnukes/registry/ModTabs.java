package com.example.realnukes.registry;

import com.example.realnukes.NukesMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, NukesMod.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.realnukes"))
            .icon(() -> new ItemStack(ModItems.NUKE_ITEMS.get(1).get()))
            .displayItems((params, out) -> {
                for (RegistryObject<Item> item : ModItems.NUKE_ITEMS) {
                    out.accept(item.get());
                }
                out.accept(ModItems.PLUNGER.get());
                out.accept(ModItems.REMOTE_DETONATOR.get());
                out.accept(ModItems.TIMER_DETONATOR.get());
                out.accept(ModItems.GEIGER_COUNTER.get());
            })
            .build());

    private ModTabs() {}
}
