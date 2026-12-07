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
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty FORMED =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("formed");

    public ReactorPortBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(FORMED, false));
    }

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

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getBlock() != oldState.getBlock()) {
            com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.notifyNearbyReactors(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean isMoving) {
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.notifyNearbyReactors(level, pos);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof ReactorPortBlockEntity port && port.getController() != null) {
            return port.getController().getComparatorOutput();
        }
        return 0;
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
                    if (player.isShiftKeyDown() && (stack.isEmpty()
                        || stack.getItem() instanceof com.cosmicchew.terminalmod.item.WrenchItem
                        || stack.getItem() instanceof com.cosmicchew.terminalmod.item.TerminalItem
                        || stack.getItem() instanceof com.cosmicchew.terminalmod.item.TinSnippersItem)) {
                    ctrl.runDiagnosticScan(player);
                    return InteractionResult.SUCCESS;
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
        if (level.getBlockEntity(pos) instanceof ReactorPortBlockEntity port) {
            NuclearReactorBlockEntity ctrl = port.getController();
            if (!level.isClientSide()) {
                if (ctrl == null) {
                    BlockPos ctrlPos = com.cosmicchew.terminalmod.block.multiblock.MultiblockHelper.findConnectedController(
                            level, pos,
                            com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.MAX_SIZE,
                            com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock::isShellBlock,
                            st -> st.getBlock() instanceof NuclearReactorBlock);
                    if (ctrlPos != null && level.getBlockEntity(ctrlPos) instanceof NuclearReactorBlockEntity foundCtrl) {
                        foundCtrl.revalidateMultiblock();
                        ctrl = foundCtrl;
                    }
                }
                if (ctrl != null) {
                    if (!NetworkSecurityHelper.canOpenDriveBay(level, ctrl.getBlockPos(), player)) {
                        player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                        return InteractionResult.FAIL;
                    }
                    if (player.isShiftKeyDown() || !ctrl.isMultiblockFormed()) {
                        ctrl.runDiagnosticScan(player);
                    } else {
                        ctrl.openMenu(player);
                    }
                } else {
                    var diag = com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.validateWithDiagnostics(level, pos);
                    NuclearReactorBlockEntity.sendDiagnosticToPlayer(level, player, diag);
                }
            } else if (ctrl == null || player.isShiftKeyDown()) {
                boolean shown = com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer.toggleAutoGuideAt(
                        level, pos, hitResult.getDirection(),
                        com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer.BlueprintType.NUCLEAR_REACTOR);
                if (shown) {
                    int s = com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer.getSelectedSize();
                    player.sendSystemMessage(Component.translatable("aioterminalmod.message.reactor.port_silhouette", s, s, s)
                            .withStyle(ChatFormatting.AQUA));
                } else {
                    player.sendSystemMessage(Component.literal("Reactor Port: Build silhouette hidden.")
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }
}