package com.example.realnukes.registry;

import com.example.realnukes.NukesMod;
import com.example.realnukes.entity.PrimedNukeEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, NukesMod.MODID);

    public static final RegistryObject<EntityType<PrimedNukeEntity>> PRIMED_NUKE = ENTITIES.register("primed_nuke",
            () -> EntityType.Builder.<PrimedNukeEntity>of(PrimedNukeEntity::new, MobCategory.MISC)
                    .fireImmune()
                    .sized(0.98F, 0.98F)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .build(NukesMod.MODID + ":primed_nuke"));

    private ModEntities() {}
}
