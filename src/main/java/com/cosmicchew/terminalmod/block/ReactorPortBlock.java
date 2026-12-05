package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ReactorPortBlockEntity;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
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

/**
 * Multiblock Nuclear Reactor I/O Port: proxies Heavy Water Coolant, Uranium Fuel Rods,
 * Depleted Rods, and FE Power directly to the linked Nuclear Reactor Controller.
 */
public class ReactorPortBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    public ReactorPortBlock(Properties properties) {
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

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ReactorPortBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof ReactorPortBlockEntity port) {
            NuclearReactorBlockEntity ctrl = port.getController();
            if (ctrl != null) {
                if (!level.isClientSide()) {
                    if (!NetworkSecurityHelper.canOpenDriveBay(level, ctrl.getBlockPos(), player)) {
                        player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                        return InteractionResult.FAIL;
                    }
                    if (ctrl.tryFillCoolantBucket(player, hand, stack)) {
                        return InteractionResult.SUCCESS;
                    }
                } else if (NuclearReactorBlockEntity.isHeavyWaterBucket(stack)) {
                    return InteractionResult.SUCCESS;
                }
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ReactorPortBlockEntity port) {
            NuclearReactorBlockEntity ctrl = port.getController();
            if (ctrl != null) {
                if (!NetworkSecurityHelper.canOpenDriveBay(level, ctrl.getBlockPos(), player)) {
                    player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                    return InteractionResult.FAIL;
                }
                ctrl.openMenu(player);
            } else {
                player.sendSystemMessage(Component.literal("Reactor Port: Not linked to a valid Nuclear Reactor multiblock (3x3x3 to 18x18x18).")
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
        return InteractionResult.SUCCESS;
    }
}