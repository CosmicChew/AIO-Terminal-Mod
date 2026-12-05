package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/**
 * Renewable Rubber Tree log block.
 * Stripping with any axe converts it to {@link ModBlocks#STRIPPED_RUBBER_LOG} and pops 1x Unprocessed Resin.
 */
public class RubberLogBlock extends RotatedPillarBlock {
    public RubberLogBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility itemAbility, boolean simulate) {
        if (itemAbility == ItemAbilities.AXE_STRIP) {
            if (!simulate && !context.getLevel().isClientSide()) {
                Block.popResourceFromFace(
                        context.getLevel(),
                        context.getClickedPos(),
                        context.getClickedFace(),
                        new ItemStack(ModItems.UNPROCESSED_RESIN.get())
                );
            }
            return ModBlocks.STRIPPED_RUBBER_LOG.get().defaultBlockState().setValue(AXIS, state.getValue(AXIS));
        }
        return super.getToolModifiedState(state, context, itemAbility, simulate);
    }
}
