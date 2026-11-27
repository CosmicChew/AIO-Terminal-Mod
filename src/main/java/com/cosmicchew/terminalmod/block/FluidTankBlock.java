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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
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

    public FluidTankBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, false)
                .setValue(SOUTH, false)
                .setValue(EAST, false)
                .setValue(WEST, false)
                .setValue(UP, false)
                .setValue(DOWN, false)
        );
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
                long bAmount = tankBe.getStoredAmount() / 1000L;
                long bCap = tankBe.getCapacity() / 1000L;
                long mBAmount = tankBe.getStoredAmount();
                long mBCap = tankBe.getCapacity();
                String fluidName = tankBe.getLockedFluid() == Fluids.EMPTY
                        ? "Empty"
                        : BuiltInRegistries.FLUID.getKey(tankBe.getLockedFluid()).getPath();
                player.sendSystemMessage(Component.literal("§3Fluid Tank ("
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
            IFluidHandler handler = tankBe.getFluidHandler(hitResult.getDirection());

            if (handler != null && net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, handler)) {
                if (!level.isClientSide()) {
                    long bAmount = tankBe.getStoredAmount() / 1000L;
                    long bCap = tankBe.getCapacity() / 1000L;
                    String fluidName = tankBe.getLockedFluid() == Fluids.EMPTY
                            ? "Empty"
                            : BuiltInRegistries.FLUID.getKey(tankBe.getLockedFluid()).getPath();
                    player.sendSystemMessage(Component.literal("§3Fluid Tank: §b" + bAmount + " §7/ §f" + bCap + " Buckets §7[§e" + fluidName + "§7]"));
                }
                return InteractionResult.SUCCESS;
            }

            // 1. Drain into empty bucket
            if (stack.is(Items.BUCKET) && handler != null) {
                if (tankBe.getStoredAmount() >= 1000L && tankBe.getLockedFluid() != Fluids.EMPTY) {
                    var bucketItem = tankBe.getLockedFluid().getBucket();
                    if (bucketItem == null || bucketItem == Items.AIR) {
                        net.minecraft.resources.Identifier fluidKey = BuiltInRegistries.FLUID.getKey(tankBe.getLockedFluid());
                        if (fluidKey != null) {
                            if (fluidKey.getPath().equals("milk") || fluidKey.toString().equals("minecraft:milk")) {
                                bucketItem = Items.MILK_BUCKET;
                            } else if (fluidKey.getNamespace().equals("sophisticatedcore") && fluidKey.getPath().contains("xp")) {
                                bucketItem = BuiltInRegistries.ITEM.get(net.minecraft.resources.Identifier.fromNamespaceAndPath("sophisticatedcore", "xp_bucket"))
                                        .map(net.minecraft.core.Holder::value)
                                        .orElse(Items.AIR);
                            }
                        }
                    }
                    if (bucketItem != null && bucketItem != Items.AIR) {
                        if (!level.isClientSide()) {
                            handler.drain(1000, IFluidHandler.FluidAction.EXECUTE);
                            if (!player.getAbilities().instabuild) {
                                stack.shrink(1);
                                ItemStack filledBucket = new ItemStack(bucketItem);
                                if (stack.isEmpty()) {
                                    player.setItemInHand(hand, filledBucket);
                                } else if (!player.getInventory().add(filledBucket)) {
                                    player.drop(filledBucket, false);
                                }
                            }
                            level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                            long bAmount = tankBe.getStoredAmount() / 1000L;
                            long bCap = tankBe.getCapacity() / 1000L;
                            String fluidName = tankBe.getLockedFluid() == Fluids.EMPTY
                                     ? "Empty"
                                    : BuiltInRegistries.FLUID.getKey(tankBe.getLockedFluid()).getPath();
                            player.sendSystemMessage(Component.literal("§3Fluid Tank: §b" + bAmount + " §7/ §f" + bCap + " Buckets §7[§e" + fluidName + "§7]"));
                        }
                        return InteractionResult.SUCCESS;
                    }
                }
            }
            // 2. Fill from fluid bucket
            else if (handler != null) {
                net.minecraft.world.level.material.Fluid bucketFluid = Fluids.EMPTY;
                if (stack.is(Items.WATER_BUCKET)) {
                    bucketFluid = Fluids.WATER;
                } else if (stack.is(Items.LAVA_BUCKET)) {
                    bucketFluid = Fluids.LAVA;
                } else if (stack.is(Items.MILK_BUCKET)) {
                    bucketFluid = net.neoforged.neoforge.common.NeoForgeMod.MILK.get();
                } else if (stack.getItem() instanceof BucketItem bItem && bItem.content != Fluids.EMPTY) {
                    bucketFluid = bItem.content;
                } else {
                    net.minecraft.resources.Identifier itemKey = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    if (itemKey != null && itemKey.getNamespace().equals("sophisticatedcore") && itemKey.getPath().contains("xp")) {
                        bucketFluid = BuiltInRegistries.FLUID.get(net.minecraft.resources.Identifier.parse("sophisticatedcore:xp_still"))
                                .map(net.minecraft.core.Holder::value)
                                .orElse(Fluids.EMPTY);
                    }
                }

                if (bucketFluid != Fluids.EMPTY) {
                    FluidStack testStack = new FluidStack(bucketFluid, 1000);
                    int filled = handler.fill(testStack, IFluidHandler.FluidAction.SIMULATE);
                    if (filled == 1000) {
                        if (!level.isClientSide()) {
                            handler.fill(testStack, IFluidHandler.FluidAction.EXECUTE);
                            if (!player.getAbilities().instabuild) {
                                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                            }
                            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                            long bAmount = tankBe.getStoredAmount() / 1000L;
                            long bCap = tankBe.getCapacity() / 1000L;
                            String fluidName = BuiltInRegistries.FLUID.getKey(tankBe.getLockedFluid()).getPath();
                            player.sendSystemMessage(Component.literal("§3Fluid Tank: §b" + bAmount + " §7/ §f" + bCap + " Buckets §7[§e" + fluidName + "§7]"));
                        }
                        return InteractionResult.SUCCESS;
                    }
                }
                // 3. Inspect tank contents when clicking without bucket
                else if (!player.isShiftKeyDown()) {
                    if (!level.isClientSide()) {
                        long bAmount = tankBe.getStoredAmount() / 1000L;
                        long bCap = tankBe.getCapacity() / 1000L;
                        String fluidName = tankBe.getLockedFluid() == Fluids.EMPTY
                                ? "Empty"
                                : BuiltInRegistries.FLUID.getKey(tankBe.getLockedFluid()).getPath();
                        player.sendSystemMessage(Component.literal("§3Fluid Tank: §b" + bAmount + " §7/ §f" + bCap + " Buckets §7[§e" + fluidName + "§7]"));
                    }
                    return InteractionResult.SUCCESS;
                }
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            FluidTankMultiblock.onTankDestroyed(level, pos, state);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        if (level instanceof Level lvl && !lvl.isClientSide()) {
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
            FluidTankMultiblock.onTankPlaced(level, pos);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidTankBlockEntity(pos, state);
    }
}
