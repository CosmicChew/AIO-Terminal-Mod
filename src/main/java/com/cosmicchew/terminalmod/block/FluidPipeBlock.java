package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.FluidPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import com.cosmicchew.terminalmod.item.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

public class FluidPipeBlock extends AbstractConduitBlock {
    private final FluidPipeTier tier;

    public FluidPipeBlock(Properties properties) {
        this(properties, FluidPipeTier.BASIC);
    }

    public FluidPipeBlock(Properties properties, FluidPipeTier tier) {
        super(properties);
        this.tier = tier;
    }

    public FluidPipeTier getTier() { return tier; }

    public boolean canConnectToSide(LevelReader level, BlockPos pos, Direction direction) {
        BlockPos neighborPos = pos.relative(direction);
        BlockState neighborState = level.getBlockState(neighborPos);
        Block neighborBlock = neighborState.getBlock();
        Direction opp = direction.getOpposite();

        // 1. Peer Fluid Pipes (keep pressurized Steam Pipe networks separate from liquid pipe networks) / Universal Cables
        if (neighborBlock instanceof FluidPipeBlock neighborPipe) {
            return neighborPipe.getTier().isSteamPipe() == this.tier.isSteamPipe();
        }
        if (neighborBlock instanceof UniversalCableBlock) {
            if (this.tier.isSteamPipe()) {
                return false;
            }
            if (level.getBlockEntity(neighborPos) instanceof UniversalCableBlockEntity neighborBe) {
                if (neighborBe.getSideMode(opp) == CableSideMode.DISABLED || !neighborBe.isFluidChannelEnabled(opp)) {
                    return false;
                }
            }
            return true;
        }

        // 2. Any block exposing NeoForge Fluid capability (sided with unsided null fallback)
        if (level instanceof Level lvl) {
            if (lvl.getCapability(Capabilities.Fluid.BLOCK, neighborPos, opp) != null
                    || lvl.getCapability(Capabilities.Fluid.BLOCK, neighborPos, null) != null) {
                return true;
            }
        }
        return false;
    }

    public static boolean canConnectTo(LevelReader level, BlockPos pos, Direction direction) {
        BlockState selfState = level.getBlockState(pos);
        if (selfState.getBlock() instanceof FluidPipeBlock selfPipe) {
            return selfPipe.canConnectToSide(level, pos, direction);
        }
        BlockPos neighborPos = pos.relative(direction);
        BlockState neighborState = level.getBlockState(neighborPos);
        Block neighborBlock = neighborState.getBlock();
        Direction opp = direction.getOpposite();
        if (neighborBlock instanceof FluidPipeBlock) {
            return true;
        }
        if (neighborBlock instanceof UniversalCableBlock) {
            if (level.getBlockEntity(neighborPos) instanceof UniversalCableBlockEntity neighborBe) {
                if (neighborBe.getSideMode(opp) == CableSideMode.DISABLED || !neighborBe.isFluidChannelEnabled(opp)) {
                    return false;
                }
            }
            return true;
        }
        if (level instanceof Level lvl) {
            if (lvl.getCapability(Capabilities.Fluid.BLOCK, neighborPos, opp) != null
                    || lvl.getCapability(Capabilities.Fluid.BLOCK, neighborPos, null) != null) {
                return true;
            }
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
            state = state.setValue(getPropertyForDirection(dir), canConnectToSide(level, pos, dir));
        }
        return state;
    }

    public static void notifyConnectedPipes(LevelReader level, BlockPos pos) {
        if (level instanceof Level lvl && !lvl.isClientSide()) {
            Set<BlockPos> visited = new HashSet<>();
            Queue<BlockPos> queue = new ArrayDeque<>();
            queue.add(pos);
            visited.add(pos);
            int checked = 0;
            while (!queue.isEmpty() && checked < 512) {
                BlockPos cur = queue.poll();
                checked++;
                if (lvl.getBlockEntity(cur) instanceof FluidPipeBlockEntity pipeBe) {
                    pipeBe.invalidateTopology();
                }
                for (Direction dir : Direction.values()) {
                    BlockPos neighborPos = cur.relative(dir);
                    if (!visited.add(neighborPos) || !lvl.isLoaded(neighborPos)) continue;
                    BlockState st = lvl.getBlockState(neighborPos);
                    Block block = st.getBlock();
                    if (block instanceof FluidPipeBlock) {
                        queue.add(neighborPos);
                    } else if (block instanceof TerminalBlock) {
                        if (lvl.getBlockEntity(neighborPos) instanceof TerminalBlockEntity tbe) {
                            tbe.invalidateNetworkTopology();
                        }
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
            notifyConnectedPipes(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof FluidPipeBlockEntity pipeBe) {
            pipeBe.dropAllUpgrades(level, pos);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        notifyConnectedPipes(level, pos);
    }

    @Override
    public void onNeighborChange(BlockState state, LevelReader level, BlockPos pos, BlockPos neighbor) {
        super.onNeighborChange(state, level, pos, neighbor);
        if (level instanceof Level lvl && !lvl.isClientSide()) {
            lvl.invalidateCapabilities(pos);
        }
        notifyConnectedPipes(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess scheduledTick, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (level instanceof Level lvl && !lvl.isClientSide()) {
            lvl.invalidateCapabilities(pos);
        }
        notifyConnectedPipes(level, pos);
        return state.setValue(getPropertyForDirection(direction), canConnectToSide(level, pos, direction));
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipeBe) {
            pipeBe.loadFromItem(stack);
        }
        if (!level.isClientSide()) {
            BlockState updated = state;
            for (Direction dir : Direction.values()) {
                updated = updated.setValue(getPropertyForDirection(dir), canConnectToSide(level, pos, dir));
            }
            if (updated != state) {
                level.setBlock(pos, updated, 3);
            }
            level.invalidateCapabilities(pos);
            level.updateNeighborsAt(pos, this);
            notifyConnectedPipes(level, pos);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipeBe) {
                Direction targetFace = getTargetDirection(pos, hitResult);
                pipeBe.openMenu(player, targetFace);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.getItem() instanceof WrenchItem) {
            return InteractionResult.PASS;
        }
        if (!player.isShiftKeyDown() && stack.isEmpty()) {
            if (!level.isClientSide()) {
                if (level.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipeBe) {
                    Direction targetFace = getTargetDirection(pos, hitResult);
                    pipeBe.openMenu(player, targetFace);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidPipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof FluidPipeBlockEntity pipeBe) {
                pipeBe.serverTick(lvl, pos, st);
            }
        };
    }
}
