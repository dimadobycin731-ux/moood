package com.example.realnukes.registry;

import com.example.realnukes.NukeTier;
import com.example.realnukes.NukesMod;
import com.example.realnukes.block.NukeBlock;
import com.example.realnukes.block.PlungerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, NukesMod.MODID);

    /** Indexed by NukeTier ordinal. */
    public static final List<RegistryObject<Block>> NUKES = new ArrayList<>();

    static {
        for (NukeTier tier : NukeTier.values()) {
            NUKES.add(BLOCKS.register("nuke_" + tier.id, () -> new NukeBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_GRAY)
                            .strength(10.0F, 1200.0F)
                            .sound(SoundType.METAL)
                            .requiresCorrectToolForDrops(), tier)));
        }
    }

    public static final RegistryObject<Block> PLUNGER = BLOCKS.register("detonator_plunger", () -> new PlungerBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.METAL)));

    public static Block nukeFor(NukeTier tier) {
        return NUKES.get(tier.ordinal()).get();
    }

    private ModBlocks() {}
}
