package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Controller block for the Industrial Steam Turbine multiblock (3x3x3 to 18x18x18).
 */
public class SteamTurbineControllerBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public SteamTurbineControllerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false)
                .setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, FORMED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(LIT, false)
                .setValue(FORMED, false);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getBlock() != oldState.getBlock()) {
            if (level.getBlockEntity(pos) instanceof SteamTurbineControllerBlockEntity turbine) {
                turbine.revalidateMultiblock();
            }
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        if (level.getBlockEntity(pos) instanceof SteamTurbineControllerBlockEntity turbine) {
            turbine.unformAll();
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            if (!NetworkSecurityHelper.canOpenDriveBay(level, pos, player)) {
                player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                return InteractionResult.FAIL;
            }
            if (level.getBlockEntity(pos) instanceof SteamTurbineControllerBlockEntity turbine) {
                if (player.isShiftKeyDown()) {
                    turbine.runDiagnosticScan(player);
                } else {
                    if (!turbine.isFormed()) {
                        turbine.revalidateMultiblock();
                    }
                    turbine.openMenu(player);
                }
            }
        } else if (player.isShiftKeyDown() || (state.hasProperty(FORMED) && !state.getValue(FORMED))) {
            boolean shown = ReactorSilhouetteRenderer.toggleAutoGuideAt(
                    level, pos, hitResult.getDirection(), ReactorSilhouetteRenderer.BlueprintType.STEAM_TURBINE);
            if (player.isShiftKeyDown()) {
                if (shown) {
                    int s = ReactorSilhouetteRenderer.getSelectedSize();
                    player.sendSystemMessage(Component.literal("Steam Turbine: Projected " + s + "x" + s + "x" + s + " silhouette.")
                            .withStyle(ChatFormatting.AQUA));
                } else {
                    player.sendSystemMessage(Component.literal("Steam Turbine: Build silhouette hidden.")
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamTurbineControllerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == ModBlockEntities.STEAM_TURBINE_CONTROLLER_BLOCK_ENTITY.get()
                ? (lvl, p, st, be) -> ((SteamTurbineControllerBlockEntity) be).serverTick(lvl, p, st)
                : null;
    }
}
