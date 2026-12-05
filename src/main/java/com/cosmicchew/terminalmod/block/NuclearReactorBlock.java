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
public class NuclearReactorBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final MachineTier tier;

    public NuclearReactorBlock(Properties properties, MachineTier tier) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false));
    }

    public MachineTier getTier() {
        return tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(LIT, false);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof NuclearReactorBlockEntity reactor) {
            if (!level.isClientSide()) {
                if (!NetworkSecurityHelper.canOpenDriveBay(level, pos, player)) {
                    player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                    return InteractionResult.FAIL;
                }
                if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.TinSnippersItem) {
                    var mb = reactor.revalidateMultiblock();
                    if (mb.valid()) {
                        player.sendSystemMessage(Component.literal(mb.message() + " | Peak: " + String.format(java.util.Locale.US, "%,d", reactor.getPeakGeneration()) + " FE/t").withStyle(ChatFormatting.GREEN));
                    } else {
                        player.sendSystemMessage(Component.literal("Reactor Status: " + mb.message() + " | Base Peak: " + String.format(java.util.Locale.US, "%,d", reactor.getPeakGeneration()) + " FE/t").withStyle(ChatFormatting.YELLOW));
                    }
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
                reactor.openMenu(player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        if (level.getBlockEntity(pos) instanceof NuclearReactorBlockEntity reactor) {
            Containers.dropContents(level, pos, reactor);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NuclearReactorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get()
                ? (lvl, pos, st, be) -> ((NuclearReactorBlockEntity) be).tick(lvl, pos, st)
                : null;
    }
}
