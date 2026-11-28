package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class TerminalBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    // Detailed 3D Voxel collision and selection bounding box
    private static final VoxelShape BASE_SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 3.0, 15.0);
    private static final VoxelShape BODY_SHAPE = Block.box(2.0, 3.0, 2.0, 14.0, 14.0, 14.0);
    private static final VoxelShape ANTENNA_SHAPE = Block.box(11.0, 14.0, 3.0, 13.0, 16.0, 5.0);
    private static final VoxelShape FULL_SHAPE = Shapes.or(BASE_SHAPE, BODY_SHAPE, ANTENNA_SHAPE);

    public TerminalBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FULL_SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hitResult) {
        if (com.cosmicchew.terminalmod.security.NetworkSecurityHelper.isWrench(stack)) {
            if (!com.cosmicchew.terminalmod.security.NetworkSecurityHelper.canDismantleOrRotate(level, pos, player)) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Access Denied: Protected by Terminal Security.").withStyle(net.minecraft.ChatFormatting.RED));
                }
                return InteractionResult.FAIL;
            }
        }
        if (player.isShiftKeyDown() && (stack.is(net.minecraft.world.item.Items.BUCKET)
                || stack.is(net.minecraft.world.item.Items.WATER_BUCKET)
                || stack.is(net.minecraft.world.item.Items.LAVA_BUCKET)
                || stack.is(net.minecraft.world.item.Items.MILK_BUCKET)
                || stack.getItem() instanceof net.minecraft.world.item.BucketItem)) {
            if (level.getBlockEntity(pos) instanceof TerminalBlockEntity be) {
                var handler = be.getFluidHandler(hitResult.getDirection());
                if (handler != null) {
                    boolean result = net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, handler);
                    if (result) {
                        return InteractionResult.SUCCESS;
                    }
                    if (stack.is(net.minecraft.world.item.Items.MILK_BUCKET)) {
                        var milkFluid = net.neoforged.neoforge.common.NeoForgeMod.MILK.get();
                        int filled = handler.fill(new net.neoforged.neoforge.fluids.FluidStack(milkFluid, 1000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                        if (filled == 1000) {
                            if (!player.getAbilities().instabuild) {
                                player.setItemInHand(hand, new ItemStack(net.minecraft.world.item.Items.BUCKET));
                            }
                            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
                            return InteractionResult.SUCCESS;
                        }
                    }
                    if (stack.is(net.minecraft.world.item.Items.BUCKET)) {
                        var milkFluid = net.neoforged.neoforge.common.NeoForgeMod.MILK.get();
                        var drained = handler.drain(new net.neoforged.neoforge.fluids.FluidStack(milkFluid, 1000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
                        if (drained.getAmount() == 1000) {
                            handler.drain(new net.neoforged.neoforge.fluids.FluidStack(milkFluid, 1000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                            if (!player.getAbilities().instabuild) {
                                stack.shrink(1);
                                ItemStack milkBucket = new ItemStack(net.minecraft.world.item.Items.MILK_BUCKET);
                                if (stack.isEmpty()) {
                                    player.setItemInHand(hand, milkBucket);
                                } else if (!player.getInventory().add(milkBucket)) {
                                    player.drop(milkBucket, false);
                                }
                            }
                            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BUCKET_FILL, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
                            return InteractionResult.SUCCESS;
                        }
                    }
                }
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof TerminalBlockEntity blockEntity) {
                com.cosmicchew.terminalmod.security.AccessRole role = blockEntity.getAccessRole(player);
                if (role == com.cosmicchew.terminalmod.security.AccessRole.NONE) {
                    level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHEST_LOCKED, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
                    String ownerName = !blockEntity.getOwnerName().isEmpty() ? blockEntity.getOwnerName() : "another player";
                    player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Access Denied: This Terminal is locked by " + ownerName).withStyle(net.minecraft.ChatFormatting.RED));
                    return InteractionResult.CONSUME;
                }
                blockEntity.openMenu(player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, ItemStack tool, boolean willHarvest, net.minecraft.world.level.material.FluidState fluid) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof TerminalBlockEntity be) {
            com.cosmicchew.terminalmod.security.AccessRole role = be.getAccessRole(player);
            if (role != com.cosmicchew.terminalmod.security.AccessRole.OWNER && !(player.level().getServer() != null && player.level().getServer().getPlayerList().isOp(player.nameAndId()))) {
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("gui.terminalmod.security.break_denied", be.getOwnerName()).withStyle(net.minecraft.ChatFormatting.RED));
                return false;
            }
        }
        return super.onDestroyedByPlayer(state, level, pos, player, tool, willHarvest, fluid);
    }

    @Override
    public void onNeighborChange(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos, BlockPos neighbor) {
        super.onNeighborChange(state, level, pos, neighbor);
        if (level.getBlockEntity(pos) instanceof TerminalBlockEntity terminalBe) {
            terminalBe.invalidateNetworkTopology();
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        // Prevent spilling contents onto ground: all items and drives are preserved inside the item block!
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        for (Direction dir : Direction.values()) {
            ItemPipeBlock.notifyConnectedTerminals(level, pos.relative(dir));
        }
    }

    @Override
    protected java.util.List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        BlockEntity be = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        if (be instanceof TerminalBlockEntity terminalBe) {
            return java.util.List.of(terminalBe.createItemWithData(this));
        }
        return java.util.List.of(new ItemStack(this));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            level.invalidateCapabilities(pos);
            if (level.getBlockEntity(pos) instanceof TerminalBlockEntity terminalBe) {
                terminalBe.invalidateNetworkTopology();
            }
        }
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof TerminalBlockEntity terminalBe) {
                terminalBe.loadFromItem(stack);
                if (placer instanceof Player player && terminalBe.getOwnerUuid() == null) {
                    terminalBe.setOwner(player.getUUID(), player.getName().getString());
                }
                terminalBe.invalidateNetworkTopology();
            }
            level.invalidateCapabilities(pos);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TerminalBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof TerminalBlockEntity terminalBe) {
                terminalBe.serverTick(lvl, pos, st);
            }
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
