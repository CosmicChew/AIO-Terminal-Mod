package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import com.cosmicchew.terminalmod.block.entity.AlloySmelterBlockEntity;
import com.cosmicchew.terminalmod.block.entity.CentrifugeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.CrystallizerBlockEntity;
import com.cosmicchew.terminalmod.block.entity.DistillationRefineryBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ElectrolyzerBlockEntity;
import com.cosmicchew.terminalmod.block.entity.LiquidMixerBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SlicerBlockEntity;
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
 * Shared block implementation for all 28 tiered processing machines (7 machine types x 4 tiers).
 */
public class TieredMachineBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final MachineType machineType;
    private final MachineTier tier;

    public TieredMachineBlock(Properties properties, MachineType machineType, MachineTier tier) {
        super(properties);
        this.machineType = machineType;
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false));
    }

    public MachineType getMachineType() {
        return machineType;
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
        if (level.getBlockEntity(pos) instanceof AbstractTieredMachineBlockEntity machine && machine.getTankCount() > 0) {
            if (!level.isClientSide()) {
                if (!NetworkSecurityHelper.canOpenDriveBay(level, pos, player)) {
                    player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                    return InteractionResult.FAIL;
                }
                if (machine.tryHandleBucketInteraction(player, hand, stack)) {
                    return InteractionResult.SUCCESS;
                }
            } else if (AbstractTieredMachineBlockEntity.isBucketCandidate(stack)) {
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
            if (level.getBlockEntity(pos) instanceof AbstractTieredMachineBlockEntity be) {
                be.openMenu(player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        if (level.getBlockEntity(pos) instanceof AbstractTieredMachineBlockEntity be) {
            Containers.dropContents(level, pos, be);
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
        return switch (this.machineType) {
            case ALLOY_SMELTER -> new AlloySmelterBlockEntity(pos, state);
            case LIQUID_MIXER -> new LiquidMixerBlockEntity(pos, state);
            case CENTRIFUGE -> new CentrifugeBlockEntity(pos, state);
            case CRYSTALLIZER -> new CrystallizerBlockEntity(pos, state);
            case SLICER -> new SlicerBlockEntity(pos, state);
            case ELECTROLYZER -> new ElectrolyzerBlockEntity(pos, state);
            case DISTILLATION_REFINERY -> new DistillationRefineryBlockEntity(pos, state);
        };
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        BlockEntityType<?> expected = switch (this.machineType) {
            case ALLOY_SMELTER -> ModBlockEntities.ALLOY_SMELTER_BLOCK_ENTITY.get();
            case LIQUID_MIXER -> ModBlockEntities.LIQUID_MIXER_BLOCK_ENTITY.get();
            case CENTRIFUGE -> ModBlockEntities.CENTRIFUGE_BLOCK_ENTITY.get();
            case CRYSTALLIZER -> ModBlockEntities.CRYSTALLIZER_BLOCK_ENTITY.get();
            case SLICER -> ModBlockEntities.SLICER_BLOCK_ENTITY.get();
            case ELECTROLYZER -> ModBlockEntities.ELECTROLYZER_BLOCK_ENTITY.get();
            case DISTILLATION_REFINERY -> ModBlockEntities.DISTILLATION_REFINERY_BLOCK_ENTITY.get();
        };
        return type == expected
                ? (lvl, pos, st, be) -> ((AbstractTieredMachineBlockEntity) be).tick(lvl, pos, st)
                : null;
    }
}
