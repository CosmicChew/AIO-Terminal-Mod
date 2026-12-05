package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.ItemPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import com.cosmicchew.terminalmod.storage.network.IItemConduitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

public class ItemPipeBlock extends Block implements EntityBlock, LiquidBlockContainer, IItemConduitBlock {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    // 3D Voxel shape components
    private static final VoxelShape CORE_SHAPE = Block.box(5.0, 5.0, 5.0, 11.0, 11.0, 11.0);
    private static final VoxelShape DOWN_SHAPE = Block.box(5.0, 0.0, 5.0, 11.0, 5.0, 11.0);
    private static final VoxelShape UP_SHAPE = Block.box(5.0, 11.0, 5.0, 11.0, 16.0, 11.0);
    private static final VoxelShape NORTH_SHAPE = Block.box(5.0, 5.0, 0.0, 11.0, 11.0, 5.0);
    private static final VoxelShape SOUTH_SHAPE = Block.box(5.0, 5.0, 11.0, 11.0, 11.0, 16.0);
    private static final VoxelShape WEST_SHAPE = Block.box(0.0, 5.0, 5.0, 5.0, 11.0, 11.0);
    private static final VoxelShape EAST_SHAPE = Block.box(11.0, 5.0, 5.0, 16.0, 11.0, 11.0);

    public ItemPipeBlock(Properties properties) {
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
    public boolean canConduitConnect(LevelReader level, BlockPos pos, Direction direction) {
        return canConnectTo(level, pos, direction);
    }

    public static boolean canConnectTo(LevelReader level, BlockPos pos, Direction direction) {
        BlockPos neighborPos = pos.relative(direction);
        BlockState neighborState = level.getBlockState(neighborPos);
        Block neighborBlock = neighborState.getBlock();
        Direction opp = direction.getOpposite();

        // 1. Peer Item Pipes / Universal Cables / Item Conduits
        if (neighborBlock instanceof ItemPipeBlock) {
            return true;
        }
        if (neighborBlock instanceof UniversalCableBlock) {
            if (level.getBlockEntity(neighborPos) instanceof UniversalCableBlockEntity neighborBe) {
                if (neighborBe.getSideMode(opp) == CableSideMode.DISABLED || !neighborBe.isItemChannelEnabled(opp)) {
                    return false;
                }
            }
            return true;
        }
        if (neighborBlock instanceof IItemConduitBlock) {
            return true;
        }

        // 2. Any block exposing NeoForge Item capability (sided with unsided null fallback)
        if (level instanceof Level lvl) {
            if (lvl.getCapability(Capabilities.Item.BLOCK, neighborPos, opp) != null
                    || lvl.getCapability(Capabilities.Item.BLOCK, neighborPos, null) != null) {
                return true;
            }
        }

        // 3. Fallback standard vanilla Container (also covers Drive Bays for conduit linking)
        BlockEntity be = level.getBlockEntity(neighborPos);
        return be instanceof Container;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = this.defaultBlockState();
        for (Direction dir : Direction.values()) {
            state = state.setValue(getPropertyForDirection(dir), canConnectTo(level, pos, dir));
        }
        return state;
    }

    public static void notifyConnectedTerminals(LevelReader level, BlockPos pos) {
        if (level instanceof Level lvl && !lvl.isClientSide()) {
            Set<BlockPos> visited = new HashSet<>();
            Queue<BlockPos> queue = new ArrayDeque<>();
            queue.add(pos);
            visited.add(pos);
            int checked = 0;
            while (!queue.isEmpty() && checked < 512) {
                BlockPos cur = queue.poll();
                checked++;
                if (lvl.getBlockEntity(cur) instanceof ItemPipeBlockEntity pipeBe) {
                    pipeBe.invalidateTopology();
                }
                for (Direction dir : Direction.values()) {
                    BlockPos neighborPos = cur.relative(dir);
                    if (!visited.add(neighborPos) || !lvl.isLoaded(neighborPos)) continue;
                    BlockState st = lvl.getBlockState(neighborPos);
                    Block block = st.getBlock();
                    if (block instanceof TerminalBlock) {
                        if (lvl.getBlockEntity(neighborPos) instanceof com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity tbe) {
                            tbe.invalidateNetworkTopology();
                        }
                    } else if (block instanceof ItemPipeBlock || block instanceof UniversalCableBlock || block instanceof IItemConduitBlock) {
                        queue.add(neighborPos);
                    }
                }
            }
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            level.invalidateCapabilities(pos);
            level.updateNeighborsAt(pos, this);
            notifyConnectedTerminals(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean isMoving) {
        net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ItemPipeBlockEntity pipeBe) {
            pipeBe.dropAllUpgrades(level, pos);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        notifyConnectedTerminals(level, pos);
    }

    @Override
    public void onNeighborChange(BlockState state, LevelReader level, BlockPos pos, BlockPos neighbor) {
        super.onNeighborChange(state, level, pos, neighbor);
        if (level instanceof Level lvl && !lvl.isClientSide()) {
            lvl.invalidateCapabilities(pos);
        }
        notifyConnectedTerminals(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess scheduledTick, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (level instanceof Level lvl && !lvl.isClientSide()) {
            lvl.invalidateCapabilities(pos);
        }
        notifyConnectedTerminals(level, pos);
        return state.setValue(getPropertyForDirection(direction), canConnectTo(level, pos, direction));
    }

    @Override
    protected boolean canBeReplaced(BlockState state, net.minecraft.world.level.material.Fluid fluid) {
        return false;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, net.minecraft.world.item.context.BlockPlaceContext context) {
        return false;
    }

    @Override
    public boolean canPlaceLiquid(@Nullable net.minecraft.world.entity.LivingEntity player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean placeLiquid(net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = CORE_SHAPE;
        if (state.getValue(DOWN)) shape = Shapes.or(shape, DOWN_SHAPE);
        if (state.getValue(UP)) shape = Shapes.or(shape, UP_SHAPE);
        if (state.getValue(NORTH)) shape = Shapes.or(shape, NORTH_SHAPE);
        if (state.getValue(SOUTH)) shape = Shapes.or(shape, SOUTH_SHAPE);
        if (state.getValue(WEST)) shape = Shapes.or(shape, WEST_SHAPE);
        if (state.getValue(EAST)) shape = Shapes.or(shape, EAST_SHAPE);
        return shape;
    }

    @Override
    protected java.util.List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        return java.util.List.of(new ItemStack(this));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof ItemPipeBlockEntity pipeBe) {
            pipeBe.loadFromItem(stack);
        }
        if (!level.isClientSide()) {
            BlockState updated = state;
            for (Direction dir : Direction.values()) {
                updated = updated.setValue(getPropertyForDirection(dir), canConnectTo(level, pos, dir));
            }
            if (updated != state) {
                level.setBlock(pos, updated, 3);
            }
            level.invalidateCapabilities(pos);
            level.updateNeighborsAt(pos, this);
            notifyConnectedTerminals(level, pos);
        }
    }

    public static Direction getTargetDirection(BlockPos pos, net.minecraft.world.phys.BlockHitResult hitResult) {
        net.minecraft.world.phys.Vec3 hit = hitResult.getLocation();
        double rx = hit.x - pos.getX();
        double ry = hit.y - pos.getY();
        double rz = hit.z - pos.getZ();

        if (rx > 11.0 / 16.0) return Direction.EAST;
        if (rx < 5.0 / 16.0) return Direction.WEST;
        if (ry > 11.0 / 16.0) return Direction.UP;
        if (ry < 5.0 / 16.0) return Direction.DOWN;
        if (rz > 11.0 / 16.0) return Direction.SOUTH;
        if (rz < 5.0 / 16.0) return Direction.NORTH;

        return hitResult.getDirection();
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof ItemPipeBlockEntity pipeBe) {
                Direction targetFace = getTargetDirection(pos, hitResult);
                pipeBe.openMenu(player, targetFace);
            }
        }
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    @Override
    protected net.minecraft.world.InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hitResult) {
        if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.WrenchItem) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        if (!player.isShiftKeyDown() && stack.isEmpty()) {
            if (!level.isClientSide()) {
                if (level.getBlockEntity(pos) instanceof ItemPipeBlockEntity pipeBe) {
                    Direction targetFace = getTargetDirection(pos, hitResult);
                    pipeBe.openMenu(player, targetFace);
                }
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ItemPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof ItemPipeBlockEntity pipeBe) {
                pipeBe.serverTick(lvl, pos, st);
            }
        };
    }
}
