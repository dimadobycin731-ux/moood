package com.example.realnukes.registry;

import com.example.realnukes.NukeTier;
import com.example.realnukes.NukesMod;
import com.example.realnukes.item.GeigerCounterItem;
import com.example.realnukes.item.NukeBlockItem;
import com.example.realnukes.item.RemoteDetonatorItem;
import com.example.realnukes.item.TimerDetonatorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, NukesMod.MODID);

    /** Indexed by NukeTier ordinal. */
    public static final List<RegistryObject<Item>> NUKE_ITEMS = new ArrayList<>();

    static {
        for (NukeTier tier : NukeTier.values()) {
            NUKE_ITEMS.add(ITEMS.register("nuke_" + tier.id, () -> new NukeBlockItem(
                    ModBlocks.nukeFor(tier), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), tier)));
        }
    }

    public static final RegistryObject<Item> PLUNGER = ITEMS.register("detonator_plunger",
            () -> new BlockItem(ModBlocks.PLUNGER.get(), new Item.Properties()));
    public static final RegistryObject<Item> REMOTE_DETONATOR = ITEMS.register("remote_detonator",
            () -> new RemoteDetonatorItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> TIMER_DETONATOR = ITEMS.register("timer_detonator",
            () -> new TimerDetonatorItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> GEIGER_COUNTER = ITEMS.register("geiger_counter",
            () -> new GeigerCounterItem(new Item.Properties().stacksTo(1)));

    private ModItems() {}
}
