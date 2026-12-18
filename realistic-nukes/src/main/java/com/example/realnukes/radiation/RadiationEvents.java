package com.example.realnukes.radiation;

import com.example.realnukes.NukesMod;
import com.example.realnukes.registry.ModEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/** Once per second applies radiation sickness to everything standing in a fallout plume. */
@Mod.EventBusSubscriber(modid = NukesMod.MODID)
public final class RadiationEvents {
    private RadiationEvents() {}

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        if (level.getGameTime() % 20L != 0L) {
            return;
        }
        RadiationData data = RadiationData.get(level);
        data.prune(level.getGameTime());
        if (data.isEmpty()) {
            return;
        }

        Set<LivingEntity> targets = new HashSet<>();
        for (RadiationData.Zone z : data.zones()) {
            double ex = z.x() + z.dirX() * z.length();
            double ez = z.z() + z.dirZ() * z.length();
            double pad = Math.max(z.width(), z.core()) + 8D;
            AABB box = new AABB(Math.min(z.x(), ex) - pad, level.getMinBuildHeight(), Math.min(z.z(), ez) - pad,
                    Math.max(z.x(), ex) + pad, level.getMaxBuildHeight(), Math.max(z.z(), ez) + pad);
            targets.addAll(level.getEntitiesOfClass(LivingEntity.class, box));
        }

        for (LivingEntity e : targets) {
            if (e instanceof ArmorStand || e.isSpectator()) {
                continue;
            }
            if (e instanceof Player p && p.isCreative()) {
                continue;
            }
            float intensity = data.intensityAt(level, e.getX(), e.getY(), e.getZ());
            if (intensity < 0.05F) {
                continue;
            }
            int amp = Mth.clamp((int) (intensity * 2.5F), 0, 3);
            e.addEffect(new MobEffectInstance(ModEffects.RADIATION.get(), 120, amp, false, true, true));
            if (intensity > 0.35F) {
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0, false, false));
            }
            if (intensity > 0.7F) {
                e.addEffect(new MobEffectInstance(MobEffects.HUNGER, 120, 1, false, false));
            }
        }
    }
}
