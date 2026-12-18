package com.example.realnukes.item;

import com.example.realnukes.radiation.RadiationData;
import com.example.realnukes.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Clicks faster the more radiation there is where you stand (while held). Right-click shows the dose rate. */
public class GeigerCounterItem extends Item {
    public GeigerCounterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            float intensity = RadiationData.get(sl).intensityAt(sl, player.getX(), player.getY(), player.getZ());
            player.displayClientMessage(Component.translatable("message.realnukes.geiger", Math.round(intensity * 1000F)), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(level instanceof ServerLevel sl) || !(entity instanceof Player player)) {
            return;
        }
        boolean held = selected || player.getOffhandItem() == stack;
        if (!held || sl.getGameTime() % 4L != 0L) {
            return;
        }
        float intensity = RadiationData.get(sl).intensityAt(sl, player.getX(), player.getY(), player.getZ());
        float chance = Math.min(0.95F, 0.03F + intensity * 1.2F);
        if (sl.random.nextFloat() < chance) {
            sl.playSound(null, player.blockPosition(), ModSounds.GEIGER.get(), SoundSource.PLAYERS, 0.5F, 0.9F + sl.random.nextFloat() * 0.3F);
        }
    }
}
