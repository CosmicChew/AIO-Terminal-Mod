package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Tiered Nuclear Reactor block (Basic -> Ultimate) consuming Uranium Fuel Rods and Heavy Water coolant.
 */
public class NuclearReactorBlock extends Block implements EntityBlock, com.cosmicchew.terminalmod.block.multiblock.IMultiblockPreviewProvider {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    private final MachineTier tier;

    @Override
    public int getBlueprintStructureType() {
        return com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry.STRUCTURE_REACTOR;
    }

    @Override
    public Direction getPreviewFacing(BlockState state) {
        return state.hasProperty(FACING) ? state.getValue(FACING) : Direction.SOUTH;
    }

    @Override
    public boolean isPreviewFormed(BlockState state, Level level, BlockPos pos) {
        return state.hasProperty(FORMED) && state.getValue(FORMED);
    }

    public NuclearReactorBlock(Properties properties, MachineTier tier) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false)
                .setValue(FORMED, false));
    }

    public MachineTier getTier() {
        return tier;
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
            if (level.getBlockEntity(pos) instanceof NuclearReactorBlockEntity reactor) {
                reactor.revalidateMultiblock();
            }
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof NuclearReactorBlockEntity reactor) {
            if (!level.isClientSide()) {
                if (!NetworkSecurityHelper.canOpenDriveBay(level, pos, player)) {
                    player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                    return InteractionResult.FAIL;
                }
                if (isDiagnosticTool(stack, player)) {
                    reactor.runDiagnosticScan(player);
                    return InteractionResult.SUCCESS;
                }
                if (reactor.tryFillCoolantBucket(player, hand, stack)) {
                    return InteractionResult.SUCCESS;
                }
            } else if (NuclearReactorBlockEntity.isHeavyWaterBucket(stack)) {
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            if (!NetworkSecurityHelper.canOpenDriveBay(level, pos, player)) {
                player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                return InteractionResult.FAIL;
            }
            if (level.getBlockEntity(pos) instanceof NuclearReactorBlockEntity reactor) {
                if (player.isShiftKeyDown()) {
                    reactor.runDiagnosticScan(player);
                } else {
                    if (!reactor.isMultiblockFormed()) {
                        reactor.revalidateMultiblock();
                    }
                    if (!reactor.isMultiblockFormed()) {
                        player.sendOverlayMessage(Component.translatable("aioterminalmod.message.reactor.incomplete")
                                .withStyle(ChatFormatting.RED));
                    }
                    reactor.openMenu(player);
                }
            }
        } else if (player.isShiftKeyDown() || (state.hasProperty(FORMED) && !state.getValue(FORMED))) {
            boolean shown = com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer.toggleForController(
                    level, pos, state, hitResult.getDirection());
            if (player.isShiftKeyDown()) {
                if (shown) {
                    int s = com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer.getSelectedSize();
                    player.sendSystemMessage(Component.translatable("aioterminalmod.message.reactor.port_silhouette", s, s, s)
                            .withStyle(ChatFormatting.AQUA));
                } else {
                    player.sendSystemMessage(Component.literal("Nuclear Reactor: Build silhouette hidden.")
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static boolean isDiagnosticTool(ItemStack stack, Player player) {
        if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.TinSnippersItem) return true;
        if (!player.isShiftKeyDown()) return false;
        return stack.isEmpty()
                || stack.getItem() instanceof com.cosmicchew.terminalmod.item.WrenchItem
                || stack.getItem() instanceof com.cosmicchew.terminalmod.item.TerminalItem;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        if (level.getBlockEntity(pos) instanceof NuclearReactorBlockEntity reactor) {
            reactor.unformAll();
            Containers.dropContents(level, pos, reactor);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof NuclearReactorBlockEntity reactor) {
            return reactor.getComparatorOutput();
        }
        return 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NuclearReactorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get()) return null;
        return level.isClientSide()
                ? (lvl, pos, st, be) -> ((NuclearReactorBlockEntity) be).clientTick(lvl, pos, st)
                : (lvl, pos, st, be) -> ((NuclearReactorBlockEntity) be).tick(lvl, pos, st);
    }
}
