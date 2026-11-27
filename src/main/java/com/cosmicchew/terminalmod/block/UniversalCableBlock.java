package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import com.cosmicchew.terminalmod.storage.network.IItemConduitBlock;
import com.cosmicchew.terminalmod.block.entity.SolidGeneratorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.FluidGeneratorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.item.WrenchItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class UniversalCableBlock extends Block implements EntityBlock, LiquidBlockContainer, IItemConduitBlock {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    private static final VoxelShape CORE_SHAPE = Block.box(5.0, 5.0, 5.0, 11.0, 11.0, 11.0);
    private static final VoxelShape DOWN_SHAPE = Block.box(5.0, 0.0, 5.0, 11.0, 5.0, 11.0);
    private static final VoxelShape UP_SHAPE = Block.box(5.0, 11.0, 5.0, 11.0, 16.0, 11.0);
    private static final VoxelShape NORTH_SHAPE = Block.box(5.0, 5.0, 0.0, 11.0, 11.0, 5.0);
    private static final VoxelShape SOUTH_SHAPE = Block.box(5.0, 5.0, 11.0, 11.0, 11.0, 16.0);
    private static final VoxelShape WEST_SHAPE = Block.box(0.0, 5.0, 5.0, 5.0, 11.0, 11.0);
    private static final VoxelShape EAST_SHAPE = Block.box(11.0, 5.0, 5.0, 16.0, 11.0, 11.0);

    public UniversalCableBlock(Properties properties) {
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
        if (level.getBlockEntity(pos) instanceof UniversalCableBlockEntity cableBe) {
            if (cableBe.getSideMode(direction) == CableSideMode.DISABLED) {
                return false;
            }
        }
        BlockPos neighborPos = pos.relative(direction);
        BlockState neighborState = level.getBlockState(neighborPos);
        Block neighborBlock = neighborState.getBlock();

        // 1. Peer Universal Cable
        if (neighborBlock instanceof UniversalCableBlock || neighborBlock instanceof IItemConduitBlock) {
            if (level.getBlockEntity(neighborPos) instanceof UniversalCableBlockEntity neighborBe) {
                if (neighborBe.getSideMode(direction.getOpposite()) == CableSideMode.DISABLED) {
                    return false;
                }
            }
            return true;
        }

        // 2. Dedicated Pipes / Cables
        if (neighborBlock instanceof PowerCableBlock || neighborBlock instanceof FluidPipeBlock || neighborBlock instanceof ItemPipeBlock) {
            return true;
        }

        // 3. Known mod machines / tanks / generators
        if (neighborBlock instanceof TerminalBlock || neighborBlock instanceof SolidGeneratorBlock ||
            neighborBlock instanceof FluidGeneratorBlock || neighborBlock instanceof FluidTankBlock) {
            return true;
        }

        BlockEntity be = level.getBlockEntity(neighborPos);
        if (be instanceof TerminalBlockEntity || be instanceof SolidGeneratorBlockEntity ||
            be instanceof FluidGeneratorBlockEntity || be instanceof FluidTankBlockEntity) {
            return true;
        }

        // 4. Any external block exposing Item, Fluid, or Energy capabilities
        if (level instanceof Level lvl) {
            Direction opp = direction.getOpposite();
            if (lvl.getCapability(Capabilities.Item.BLOCK, neighborPos, opp) != null) return true;
            if (lvl.getCapability(Capabilities.Fluid.BLOCK, neighborPos, opp) != null) return true;
            if (lvl.getCapability(Capabilities.Energy.BLOCK, neighborPos, opp) != null) return true;
        }

        // 5. Fallback standard Container
        if (be instanceof Container) {
            return true;
        }

        return false;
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

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            level.invalidateCapabilities(pos);
            ItemPipeBlock.notifyConnectedTerminals(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean isMoving) {
        net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof UniversalCableBlockEntity cableBe) {
            net.minecraft.world.Containers.dropContents(level, pos, cableBe.getUpgradeContainer());
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        ItemPipeBlock.notifyConnectedTerminals(level, pos);
    }

    @Override
    public void onNeighborChange(BlockState state, LevelReader level, BlockPos pos, BlockPos neighbor) {
        super.onNeighborChange(state, level, pos, neighbor);
        ItemPipeBlock.notifyConnectedTerminals(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess scheduledTick, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        ItemPipeBlock.notifyConnectedTerminals(level, pos);
        return state.setValue(getPropertyForDirection(direction), canConnectTo(level, pos, direction));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof UniversalCableBlockEntity cableBe) {
            cableBe.loadFromItem(stack);
        }
    }

    public static boolean isCenterHub(BlockPos pos, BlockHitResult hitResult) {
        Vec3 hit = hitResult.getLocation();
        double rx = hit.x - pos.getX();
        double ry = hit.y - pos.getY();
        double rz = hit.z - pos.getZ();

        // The center core is [5/16 .. 11/16] in all three dimensions
        return rx >= (4.99 / 16.0) && rx <= (11.01 / 16.0) &&
               ry >= (4.99 / 16.0) && ry <= (11.01 / 16.0) &&
               rz >= (4.99 / 16.0) && rz <= (11.01 / 16.0);
    }

    public static Direction getTargetDirection(BlockPos pos, BlockHitResult hitResult) {
        Vec3 hit = hitResult.getLocation();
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
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof UniversalCableBlockEntity cableBe) {
            boolean isHub = isCenterHub(pos, hitResult);
            boolean isWrench = stack.getItem() instanceof WrenchItem;

            if (isWrench) {
                if (player.isShiftKeyDown() || isHub) {
                    // Open configuration screen
                    if (!level.isClientSide()) {
                        cableBe.openMenu(player);
                    }
                    return InteractionResult.SUCCESS;
                } else {
                    // Cycle specific arm mode
                    if (!level.isClientSide()) {
                        Direction targetDir = getTargetDirection(pos, hitResult);
                        cableBe.cycleSideMode(targetDir, player);
                        level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.5F);
                    }
                    return InteractionResult.SUCCESS;
                }
            } else if (stack.isEmpty() || player.isShiftKeyDown()) {
                if (!level.isClientSide()) {
                    cableBe.openMenu(player);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof UniversalCableBlockEntity cableBe) {
                if (player.isShiftKeyDown() || isCenterHub(pos, hitResult)) {
                    cableBe.openMenu(player);
                } else {
                    Direction targetDir = getTargetDirection(pos, hitResult);
                    CableSideMode mode = cableBe.getSideMode(targetDir);
                    player.sendSystemMessage(
                            Component.literal("Universal Cable [")
                                    .withStyle(ChatFormatting.DARK_PURPLE)
                                    .append(Component.literal(targetDir.getName().toUpperCase()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                                    .append(Component.literal("]: "))
                                    .append(Component.literal(mode.getDisplayName()).withStyle(mode.getColor(), ChatFormatting.BOLD))
                                    .append(Component.literal(" | Items: ").withStyle(ChatFormatting.GRAY))
                                    .append(Component.literal(cableBe.isItemChannelEnabled() ? "ON" : "OFF").withStyle(cableBe.isItemChannelEnabled() ? ChatFormatting.GREEN : ChatFormatting.RED))
                                    .append(Component.literal(" | Fluids: ").withStyle(ChatFormatting.GRAY))
                                    .append(Component.literal(cableBe.isFluidChannelEnabled() ? "ON" : "OFF").withStyle(cableBe.isFluidChannelEnabled() ? ChatFormatting.AQUA : ChatFormatting.RED))
                                    .append(Component.literal(" | FE: ").withStyle(ChatFormatting.GRAY))
                                    .append(Component.literal(cableBe.isEnergyChannelEnabled() ? "ON" : "OFF").withStyle(cableBe.isEnergyChannelEnabled() ? ChatFormatting.YELLOW : ChatFormatting.RED))
                    );
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean canPlaceLiquid(@Nullable LivingEntity player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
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
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        BlockEntity be = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        if (be instanceof UniversalCableBlockEntity cableBe) {
            return List.of(cableBe.createItemWithData(this));
        }
        return List.of(new ItemStack(this));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new UniversalCableBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof UniversalCableBlockEntity cableBe) {
                cableBe.serverTick(lvl, pos, st);
            }
        };
    }
}
