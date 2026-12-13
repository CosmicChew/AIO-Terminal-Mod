package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import com.cosmicchew.terminalmod.block.multiblock.FluidTankMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class FluidTankBlock extends Block implements EntityBlock {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    private static final VoxelShape BASE_SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);
    private static final VoxelShape FRAME_SHAPE = Shapes.or(
            Block.box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0),
            Block.box(0.0, 14.0, 0.0, 16.0, 16.0, 16.0),
            Block.box(0.0, 2.0, 0.0, 2.0, 14.0, 2.0),
            Block.box(14.0, 2.0, 0.0, 16.0, 14.0, 2.0),
            Block.box(0.0, 2.0, 14.0, 2.0, 14.0, 16.0),
            Block.box(14.0, 2.0, 14.0, 16.0, 14.0, 16.0)
    );
    private static final VoxelShape FULL_SHAPE = Shapes.or(BASE_SHAPE, FRAME_SHAPE);

    private final TankTier tier;

    public FluidTankBlock(Properties properties) {
        this(properties, TankTier.BASIC);
    }

    public FluidTankBlock(Properties properties, TankTier tier) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, false)
                .setValue(SOUTH, false)
                .setValue(EAST, false)
                .setValue(WEST, false)
                .setValue(UP, false)
                .setValue(DOWN, false)
        );
    }

    public TankTier getTier() {
        return tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }

    public static BooleanProperty getPropertyForDirection(Direction dir) {
        return switch (dir) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FULL_SHAPE;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentState, Direction direction) {
        if (adjacentState.is(this) && state.getValue(getPropertyForDirection(direction))) {
            return true;
        }
        return super.skipRendering(state, adjacentState, direction);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof FluidTankBlockEntity tankBe) {
            if (!level.isClientSide()) {
                if (tankBe.isCreative() && player.isShiftKeyDown()) {
                    tankBe.clearCreativeTank();
                    player.sendSystemMessage(Component.literal("§dCreative Fluid Tank: §7Cleared (Empty)"));
                    return InteractionResult.SUCCESS;
                }
                String fluidName = tankBe.getLockedFluid() == Fluids.EMPTY
                        ? "Empty"
                        : BuiltInRegistries.FLUID.getKey(tankBe.getLockedFluid()).getPath();
                if (tankBe.isCreative()) {
                    player.sendSystemMessage(Component.literal("§dCreative Fluid Tank: §dCreative (Infinite) §7[§e" + fluidName + "§7]"));
                    return InteractionResult.SUCCESS;
                }
                long bAmount = tankBe.getStoredAmount() / 1000L;
                long bCap = tankBe.getCapacity() / 1000L;
                long mBAmount = tankBe.getStoredAmount();
                long mBCap = tankBe.getCapacity();
                player.sendSystemMessage(Component.literal("§3" + tier.getDisplayName() + " ("
                        + tankBe.getMultiblockWidth() + "x" + tankBe.getMultiblockDepth() + "x" + tankBe.getMultiblockHeight()
                        + "): §b" + String.format(java.util.Locale.US, "%,d", mBAmount) + " §7/ §f"
                        + String.format(java.util.Locale.US, "%,d", mBCap) + " mB (§e" + bAmount + "/" + bCap + " B§7) [§e" + fluidName + "§7]"));
            }
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof FluidTankBlockEntity tankBe) {
            if (tankBe.isCreative() && com.cosmicchew.terminalmod.security.NetworkSecurityHelper.isWrench(stack)) {
                if (!level.isClientSide()) {
                    tankBe.clearCreativeTank();
                    player.sendSystemMessage(Component.literal("§dCreative Fluid Tank: §7Cleared (Empty)"));
                }
                return InteractionResult.SUCCESS;
            }
            ResourceHandler<FluidResource> handler = tankBe.getFluidResourceHandler(hitResult.getDirection());

            boolean interacted = false;
            if (handler != null) {
                try (Transaction tx = Transaction.openRoot()) {
                    interacted = FluidUtil.interactWithFluidHandler(player, hand, pos, handler, tx);
                    if (interacted && !level.isClientSide()) {
                        tx.commit();
                    }
                }
            }

            if (interacted) {
                if (!level.isClientSide()) {
                    String fluidName = tankBe.getLockedFluid() == Fluids.EMPTY
                            ? "Empty"
                            : BuiltInRegistries.FLUID.getKey(tankBe.getLockedFluid()).getPath();
                    if (tankBe.isCreative()) {
                        player.sendSystemMessage(Component.literal("§dCreative Fluid Tank: §dCreative (Infinite) §7[§e" + fluidName + "§7]"));
                    } else {
                        long bAmount = tankBe.getStoredAmount() / 1000L;
                        long bCap = tankBe.getCapacity() / 1000L;
                        player.sendSystemMessage(Component.literal("§3" + tier.getDisplayName() + ": §b" + bAmount + " §7/ §f" + bCap + " Buckets §7[§e" + fluidName + "§7]"));
                    }
                }
                return InteractionResult.SUCCESS;
            }

            // Inspect tank contents when clicking without a fluid container (container handling is done via FluidUtil above)
            if (handler != null && !player.isShiftKeyDown() && ItemAccess.forStack(stack).oneByOne().getCapability(Capabilities.Fluid.ITEM) == null) {
                if (!level.isClientSide()) {
                    String fluidName = tankBe.getLockedFluid() == Fluids.EMPTY ? "Empty" : new FluidStack(tankBe.getLockedFluid(), 1).getHoverName().getString();
                    if (tankBe.isCreative()) {
                        player.sendSystemMessage(Component.literal("§dCreative Fluid Tank: §dCreative (Infinite) §7[§e" + fluidName + "§7]"));
                    } else {
                        long bAmount = tankBe.getStoredAmount() / 1000L;
                        long bCap = tankBe.getCapacity() / 1000L;
                        player.sendSystemMessage(Component.literal("§3" + tier.getDisplayName() + ": §b" + bAmount + " §7/ §f" + bCap + " Buckets §7[§e" + fluidName + "§7]"));
                    }
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !this.tier.isCreative()) {
            FluidTankMultiblock.onTankDestroyed(level, pos, state);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        if (level instanceof Level lvl && !lvl.isClientSide() && !this.tier.isCreative()) {
            FluidTankMultiblock.onTankDestroyed(lvl, pos, state);
        }
        super.destroy(level, pos, state);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (!drops.isEmpty()) {
            return drops;
        }
        BlockEntity be = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        if (be instanceof FluidTankBlockEntity tankBe) {
            return List.of(tankBe.createItemWithData(this));
        }
        return List.of(new ItemStack(this));
    }

    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        if (level.getBlockEntity(pos) instanceof FluidTankBlockEntity tankBe) {
            if (includeData) {
                return tankBe.createItemWithData(this);
            }
        }
        return super.getCloneItemStack(level, pos, state, includeData);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof FluidTankBlockEntity tankBe) {
                tankBe.loadFromItem(stack);
            }
            if (!this.tier.isCreative()) {
                FluidTankMultiblock.onTankPlaced(level, pos);
            }
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidTankBlockEntity(pos, state);
    }
}
