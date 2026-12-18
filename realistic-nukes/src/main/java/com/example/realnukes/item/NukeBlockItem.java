package com.example.realnukes.item;

import com.example.realnukes.NukeTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class NukeBlockItem extends BlockItem {
    private final NukeTier tier;

    public NukeBlockItem(Block block, Properties properties, NukeTier tier) {
        super(block, properties);
        this.tier = tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("tooltip.realnukes.radius", tier.effectiveRadius()).withStyle(ChatFormatting.RED));
        tips.add(Component.translatable("tooltip.realnukes.arming").withStyle(ChatFormatting.GRAY));
    }
}
