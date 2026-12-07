package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.AioElevatorOutputPortBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public class AioElevatorOutputPortBlock extends BaseEntityBlock {
    public static final MapCodec<AioElevatorOutputPortBlock> CODEC = simpleCodec(AioElevatorOutputPortBlock::new);

    public AioElevatorOutputPortBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AioElevatorOutputPortBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ModBlockEntities.AIO_ELEVATOR_OUTPUT_PORT_BE.get(),
                AioElevatorOutputPortBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof AioElevatorOutputPortBlockEntity be) {
            int itemCount = be.getTotalItemCount();
            player.sendOverlayMessage(Component.literal(String.format(Locale.US,
                    "AIO Elevator Output Port: %,d items | %,d / %,d mB fluid (Auto-Ejecting)",
                    itemCount, be.getFluidAmount(), AioElevatorOutputPortBlockEntity.MAX_FLUID))
                    .withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof AioElevatorOutputPortBlockEntity be) {
            Containers.dropContents(level, pos, be);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
