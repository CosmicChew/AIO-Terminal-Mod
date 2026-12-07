package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.block.multiblock.IMultiblockPreviewProvider;
import com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry;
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
public class SteamTurbineControllerBlock extends Block implements EntityBlock, IMultiblockPreviewProvider {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    @Override
    public int getBlueprintStructureType() {
        return MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE;
    }

    @Override
    public Direction getPreviewFacing(BlockState state) {
        return state.hasProperty(FACING) ? state.getValue(FACING) : Direction.SOUTH;
    }

    @Override
    public boolean isPreviewFormed(BlockState state, Level level, BlockPos pos) {
        return state.hasProperty(FORMED) && state.getValue(FORMED);
    }

    @Override
    public int getMinPreviewSize() {
        return 5;
    }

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
            Direction ctrlFacing = getPreviewFacing(state);
            boolean shown = com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer.toggleForController(
                    level, pos, state, hitResult.getDirection());
            if (player.isShiftKeyDown()) {
                if (shown) {
                    int s = Math.max(5, com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer.getSelectedSize());
                    player.sendSystemMessage(Component.translatable(
                                    "aioterminalmod.message.steam_turbine.silhouette_projected",
                                    s, s, s, ctrlFacing.getName())
                            .withStyle(ChatFormatting.AQUA));
                } else {
                    player.sendSystemMessage(Component.translatable("aioterminalmod.message.steam_turbine.silhouette_hidden")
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
        if (type != ModBlockEntities.STEAM_TURBINE_CONTROLLER_BLOCK_ENTITY.get()) return null;
        return level.isClientSide()
                ? (lvl, p, st, be) -> ((SteamTurbineControllerBlockEntity) be).clientTick(lvl, p, st)
                : (lvl, p, st, be) -> ((SteamTurbineControllerBlockEntity) be).serverTick(lvl, p, st);
    }
}
