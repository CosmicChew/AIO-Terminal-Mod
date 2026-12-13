package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.FluidGeneratorBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

public class FluidGeneratorBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final GeneratorTier tier;

    public FluidGeneratorBlock(Properties properties) {
        this(properties, GeneratorTier.BASIC_FLUID);
    }

    public FluidGeneratorBlock(Properties properties, GeneratorTier tier) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false));
    }

    public GeneratorTier getTier() {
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
        if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.WrenchItem) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer sp
                && !com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat.canInteractInClaim(sp, pos)) {
            return InteractionResult.FAIL;
        }
        if (level.getBlockEntity(pos) instanceof FluidGeneratorBlockEntity be) {
            ResourceHandler<FluidResource> handler = be.getFluidResourceHandler(hitResult.getDirection());
            if (handler != null) {
                // Handle standard fluid containers / buckets
                boolean success;
                try (Transaction tx = Transaction.openRoot()) {
                    success = FluidUtil.interactWithFluidHandler(player, hand, pos, handler, tx);
                    if (success && !level.isClientSide()) {
                        tx.commit();
                    }
                }
                if (success) {
                    return InteractionResult.SUCCESS;
                }
            }

            if (!player.isShiftKeyDown() && stack.isEmpty()) {
                if (!level.isClientSide()) {
                    be.openMenu(player);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean isMoving) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof FluidGeneratorBlockEntity generatorBe) {
            net.minecraft.world.Containers.dropContents(level, pos, generatorBe);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp
                    && !com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat.canInteractInClaim(sp, pos)) {
                return InteractionResult.FAIL;
            }
            if (level.getBlockEntity(pos) instanceof FluidGeneratorBlockEntity be) {
                be.openMenu(player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected java.util.List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        return java.util.List.of(new ItemStack(this));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidGeneratorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) {
            return null;
        }
        return blockEntityType == ModBlockEntities.FLUID_GENERATOR_BLOCK_ENTITY.get()
                ? (lvl, p, s, be) -> ((FluidGeneratorBlockEntity) be).tick(lvl, p, s)
                : null;
    }
}
