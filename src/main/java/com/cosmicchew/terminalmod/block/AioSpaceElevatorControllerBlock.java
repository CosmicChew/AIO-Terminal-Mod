package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.AioSpaceElevatorControllerBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class AioSpaceElevatorControllerBlock extends BaseEntityBlock {
    public static final MapCodec<AioSpaceElevatorControllerBlock> CODEC = simpleCodec(AioSpaceElevatorControllerBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public AioSpaceElevatorControllerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(FORMED, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(FORMED, false);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AioSpaceElevatorControllerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ModBlockEntities.AIO_SPACE_ELEVATOR_CONTROLLER_BE.get(),
                AioSpaceElevatorControllerBlockEntity::serverTick);
    }

    @Override
    protected net.minecraft.world.InteractionResult useItemOn(
            net.minecraft.world.item.ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            net.minecraft.world.InteractionHand hand,
            BlockHitResult hit
    ) {
        boolean isDiag = stack.getItem() instanceof com.cosmicchew.terminalmod.item.TinSnippersItem
                || stack.getItem() instanceof com.cosmicchew.terminalmod.item.WrenchItem
                || stack.getItem() instanceof com.cosmicchew.terminalmod.item.TerminalItem;
        if (isDiag) {
            if (level.isClientSide() && !state.getValue(FORMED)) {
                com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer.showSpaceElevatorGuideAt(
                        level, pos, state.getValue(FACING));
            } else if (!level.isClientSide() && player instanceof ServerPlayer sp
                    && level.getBlockEntity(pos) instanceof AioSpaceElevatorControllerBlockEntity be) {
                var res = be.revalidate();
                sp.sendOverlayMessage(Component.literal(res.message())
                        .withStyle(res.valid() ? ChatFormatting.AQUA : ChatFormatting.YELLOW));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            if (!state.getValue(FORMED)) {
                com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer.showSpaceElevatorGuideAt(
                        level, pos, state.getValue(FACING));
            }
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof AioSpaceElevatorControllerBlockEntity be) {
            var res = be.revalidate();
            if (!res.valid()) {
                sp.sendOverlayMessage(Component.literal(res.message()).withStyle(ChatFormatting.RED));
                return InteractionResult.SUCCESS;
            }
            sp.openMenu(be, buf -> {
                CompoundTag tag = new CompoundTag();
                tag.putLong("BlockPos", pos.asLong());
                buf.writeNbt(tag);
            });
        }
        return InteractionResult.SUCCESS;
    }
}
