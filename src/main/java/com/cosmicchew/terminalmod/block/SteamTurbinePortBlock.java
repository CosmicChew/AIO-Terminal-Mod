package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SteamTurbinePortBlockEntity;
import com.cosmicchew.terminalmod.block.multiblock.MultiblockHelper;
import com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Industrial Steam Turbine Port:
 * - Accepts Superheated Steam input and exports Heavy Water Condensate.
 * - Exports generated FE to Universal Cables / Power Banks.
 */
public class SteamTurbinePortBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public SteamTurbinePortBlock(Properties properties) {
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
            SteamTurbineMultiblock.notifyNearbyTurbines(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        SteamTurbineMultiblock.notifyNearbyTurbines(level, pos);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamTurbinePortBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return (lvl, p, st, be) -> {
            if (be instanceof SteamTurbinePortBlockEntity port) {
                port.serverTick(lvl, p);
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof SteamTurbinePortBlockEntity port) {
            SteamTurbineControllerBlockEntity ctrl = port.getController();
            if (!level.isClientSide()) {
                if (ctrl == null) {
                    BlockPos ctrlPos = MultiblockHelper.findConnectedController(
                            level, pos, SteamTurbineMultiblock.MAX_SIZE,
                            SteamTurbineMultiblock::isShellBlock,
                            st -> st.getBlock() instanceof SteamTurbineControllerBlock);
                    if (ctrlPos != null && level.getBlockEntity(ctrlPos) instanceof SteamTurbineControllerBlockEntity foundCtrl) {
                        foundCtrl.revalidateMultiblock();
                        ctrl = foundCtrl;
                    }
                }
                if (ctrl != null) {
                    if (!NetworkSecurityHelper.canOpenDriveBay(level, ctrl.getBlockPos(), player)) {
                        player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                        return InteractionResult.FAIL;
                    }
                    if (player.isShiftKeyDown() || !ctrl.isFormed()) {
                        ctrl.runDiagnosticScan(player);
                    } else {
                        ctrl.openMenu(player);
                    }
                } else {
                    var diag = SteamTurbineMultiblock.validateWithDiagnostics(level, pos);
                    SteamTurbineControllerBlockEntity.sendDiagnosticToPlayer(level, player, diag);
                }
            } else if (ctrl == null || player.isShiftKeyDown()) {
                boolean shown = com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer.toggleAutoGuideAt(
                        level, pos, hitResult.getDirection(),
                        com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer.BlueprintType.STEAM_TURBINE);
                if (shown) {
                    int s = Math.max(5, com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer.getSelectedSize());
                    player.sendSystemMessage(Component.literal("Turbine Port: Projected " + s + "x" + s + "x" + s + " silhouette.")
                            .withStyle(ChatFormatting.AQUA));
                } else {
                    player.sendSystemMessage(Component.literal("Turbine Port: Build silhouette hidden.")
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }
}
