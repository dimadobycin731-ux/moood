package com.example.realnukes.item;

import com.example.realnukes.block.NukeBlock;
import com.example.realnukes.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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

import java.util.List;

/** Single-use timer charge. Sneak + right-click in the air cycles the delay; right-click a bomb to start the countdown. */
public class TimerDetonatorItem extends Item {
    private static final int[] PRESETS = {10, 30, 60, 120, 300};

    public TimerDetonatorItem(Properties properties) {
        super(properties);
    }

    private static int seconds(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains("Seconds") ? tag.getInt("Seconds") : 30;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                int current = seconds(stack);
                int next = PRESETS[0];
                for (int i = 0; i < PRESETS.length; i++) {
                    if (PRESETS[i] == current) {
                        next = PRESETS[(i + 1) % PRESETS.length];
                        break;
                    }
                }
                stack.getOrCreateTag().putInt("Seconds", next);
                player.displayClientMessage(Component.translatable("message.realnukes.timer_set", next), true);
                level.playSound(null, player.blockPosition(), ModSounds.BEEP.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (!(level.getBlockState(pos).getBlock() instanceof NukeBlock nuke)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            int secs = seconds(ctx.getItemInHand());
            nuke.ignite(level, pos, secs * 20);
            Player player = ctx.getPlayer();
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.realnukes.timer_started", secs), true);
                if (!player.getAbilities().instabuild) {
                    ctx.getItemInHand().shrink(1);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("tooltip.realnukes.timer", seconds(stack)).withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("tooltip.realnukes.timer_help").withStyle(ChatFormatting.DARK_GRAY));
    }
}
