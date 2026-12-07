package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.AioElevatorPortBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class AioElevatorPortBlock extends BaseEntityBlock {
    public static final MapCodec<AioElevatorPortBlock> CODEC = simpleCodec(AioElevatorPortBlock::new);

    public AioElevatorPortBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AioElevatorPortBlockEntity(pos, state);
    }
}
