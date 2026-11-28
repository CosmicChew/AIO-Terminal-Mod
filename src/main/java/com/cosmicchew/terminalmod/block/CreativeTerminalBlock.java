package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class CreativeTerminalBlock extends TerminalBlock {
    public CreativeTerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof TerminalBlockEntity terminalBe) {
                terminalBe.ensureCreativeDefaults();
            }
        }
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof TerminalBlockEntity terminalBe) {
                terminalBe.ensureCreativeDefaults();
            }
        }
    }
}
