package com.example.realnukes.item;

import com.example.realnukes.NukeConfig;
import com.example.realnukes.block.NukeBlock;
import com.example.realnukes.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Radio detonator. Right-click a bomb to link. Right-click in the air to ARM (10 s window),
 * right-click again inside the window to send the signal. Works at any distance as long as the bomb's chunk is loaded.
 */
public class RemoteDetonatorItem extends Item {
    private static final long ARM_WINDOW_TICKS = 200L;

    public RemoteDetonatorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (!(level.getBlockState(pos).getBlock() instanceof NukeBlock)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            CompoundTag tag = ctx.getItemInHand().getOrCreateTag();
            tag.putString("Dim", level.dimension().location().toString());
            tag.putInt("X", pos.getX());
            tag.putInt("Y", pos.getY());
            tag.putInt("Z", pos.getZ());
            tag.putLong("ArmedUntil", 0L);
            Player player = ctx.getPlayer();
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.realnukes.linked", pos.getX(), pos.getY(), pos.getZ()), true);
                level.playSound(null, player.blockPosition(), ModSounds.BEEP.get(), SoundSource.PLAYERS, 1.0F, 1.2F);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains("Dim")) {
            player.displayClientMessage(Component.translatable("message.realnukes.not_linked"), true);
            return InteractionResultHolder.fail(stack);
        }
        long now = level.getGameTime();
        if (tag.getLong("ArmedUntil") > now) {
            fire(level, player, tag);
        } else {
            tag.putLong("ArmedUntil", now + ARM_WINDOW_TICKS);
            player.displayClientMessage(Component.translatable("message.realnukes.armed"), true);
            level.playSound(null, player.blockPosition(), ModSounds.BEEP.get(), SoundSource.PLAYERS, 1.2F, 1.6F);
        }
        player.getCooldowns().addCooldown(this, 15);
        return InteractionResultHolder.success(stack);
    }

    private void fire(Level level, Player player, CompoundTag tag) {
        tag.putLong("ArmedUntil", 0L);
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(tag.getString("Dim")));
        ServerLevel target = server.getLevel(key);
        BlockPos pos = new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
        if (target == null || !target.isLoaded(pos)) {
            player.displayClientMessage(Component.translatable("message.realnukes.not_loaded"), true);
            return;
        }
        BlockState state = target.getBlockState(pos);
        if (state.getBlock() instanceof NukeBlock nuke) {
            nuke.ignite(target, pos, NukeConfig.REMOTE_FUSE_TICKS.get());
            player.displayClientMessage(Component.translatable("message.realnukes.signal_sent"), true);
        } else {
            tag.remove("Dim");
            player.displayClientMessage(Component.translatable("message.realnukes.link_lost"), true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("Dim")) {
            tips.add(Component.translatable("tooltip.realnukes.linked", tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"))
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tips.add(Component.translatable("tooltip.realnukes.remote_help").withStyle(ChatFormatting.GRAY));
        }
    }
}
