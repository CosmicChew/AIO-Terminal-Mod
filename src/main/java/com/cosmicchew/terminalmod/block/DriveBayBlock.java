package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.DriveBayBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class DriveBayBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    public DriveBayBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hitResult) {
        if (NetworkSecurityHelper.isWrench(stack)) {
            if (!NetworkSecurityHelper.canDismantleOrRotate(level, pos, player)) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                }
                return InteractionResult.FAIL;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            if (!NetworkSecurityHelper.canOpenDriveBay(level, pos, player)) {
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHEST_LOCKED, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
                player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security").withStyle(ChatFormatting.RED));
                return InteractionResult.CONSUME;
            }
            if (level.getBlockEntity(pos) instanceof DriveBayBlockEntity be) {
                be.openMenu(player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, ItemStack tool, boolean willHarvest, net.minecraft.world.level.material.FluidState fluid) {
        if (!level.isClientSide()) {
            if (!NetworkSecurityHelper.canBreakNetworkBlock(level, pos, player)) {
                TerminalBlockEntity terminal = NetworkSecurityHelper.getNetworkTerminal(level, pos);
                String owner = terminal != null && !terminal.getOwnerName().isEmpty() ? terminal.getOwnerName() : "Owner";
                player.sendOverlayMessage(Component.translatable("gui.aioterminalmod.security.break_denied", owner).withStyle(ChatFormatting.RED));
                return false;
            }
        }
        return super.onDestroyedByPlayer(state, level, pos, player, tool, willHarvest, fluid);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DriveBayBlockEntity(pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            notifyNetworkTerminals(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        if (level.getBlockEntity(pos) instanceof DriveBayBlockEntity be) {
            Containers.dropContents(level, pos, be);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        notifyNetworkTerminals(level, pos);
    }

    private static void notifyNetworkTerminals(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos nPos = pos.relative(dir);
            if (!level.isLoaded(nPos)) continue;
            BlockEntity be = level.getBlockEntity(nPos);
            if (be instanceof TerminalBlockEntity tbe) {
                tbe.invalidateNetworkTopology();
            } else if (com.cosmicchew.terminalmod.storage.network.StorageNetwork.isConduitNode(level, nPos, level.getBlockState(nPos).getBlock())) {
                com.cosmicchew.terminalmod.block.ItemPipeBlock.notifyConnectedTerminals(level, nPos);
            }
        }
    }
}
