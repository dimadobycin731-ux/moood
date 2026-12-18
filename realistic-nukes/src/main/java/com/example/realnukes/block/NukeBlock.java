package com.example.realnukes.block;

import com.example.realnukes.NukeConfig;
import com.example.realnukes.NukeTier;
import com.example.realnukes.entity.PrimedNukeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * An inert nuclear bomb. It cannot be broken by conventional explosions (huge blast resistance) and
 * is armed by: a redstone signal (wired detonator / plunger), the remote detonator or the timer detonator.
 * Arming replaces the block with a {@link PrimedNukeEntity} that counts down and runs the whole blast.
 */
public class NukeBlock extends Block {
    private final NukeTier tier;

    public NukeBlock(BlockBehaviour.Properties properties, NukeTier tier) {
        super(properties);
        this.tier = tier;
    }

    public NukeTier getTier() {
        return tier;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        if (!level.isClientSide && !oldState.is(state.getBlock()) && level.hasNeighborSignal(pos)) {
            ignite(level, pos, NukeConfig.REDSTONE_FUSE_TICKS.get());
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        if (!level.isClientSide && level.hasNeighborSignal(pos)) {
            ignite(level, pos, NukeConfig.REDSTONE_FUSE_TICKS.get());
        }
    }

    /** Replaces this block with a primed bomb entity. */
    public void ignite(Level level, BlockPos pos, int fuseTicks) {
        if (level.isClientSide) {
            return;
        }
        level.removeBlock(pos, false);
        PrimedNukeEntity bomb = new PrimedNukeEntity(level, pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, tier, fuseTicks);
        level.addFreshEntity(bomb);
        level.playSound(null, pos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(null, GameEvent.PRIME_FUSE, pos);
    }
}
