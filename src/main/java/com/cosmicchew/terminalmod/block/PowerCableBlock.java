package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.PowerCableBlockEntity;
import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import com.cosmicchew.terminalmod.item.WrenchItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

import java.util.List;
import java.util.Locale;

public class PowerCableBlock extends AbstractConduitBlock {
    private final PowerCableTier tier;

    public PowerCableBlock(Properties properties) {
        this(properties, PowerCableTier.BASIC);
    }

    public PowerCableBlock(Properties properties, PowerCableTier tier) {
        super(properties);
        this.tier = tier;
    }

    public PowerCableTier getTier() { return tier; }

    public static boolean canConnectTo(LevelReader level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof PowerCableBlockEntity cableBe) {
            if (cableBe.getSideMode(direction) == CableSideMode.DISABLED) {
                return false;
            }
        }
        BlockPos neighborPos = pos.relative(direction);
        BlockState neighborState = level.getBlockState(neighborPos);
        Block neighborBlock = neighborState.getBlock();
        Direction opp = direction.getOpposite();

        // 1. Peer Power Cable & Universal Cable (respecting peer DISABLED side modes)
        if (neighborBlock instanceof PowerCableBlock) {
            if (level.getBlockEntity(neighborPos) instanceof PowerCableBlockEntity neighborBe) {
                if (neighborBe.getSideMode(opp) == CableSideMode.DISABLED) {
                    return false;
                }
            }
            return true;
        }
        if (neighborBlock instanceof UniversalCableBlock) {
            if (level.getBlockEntity(neighborPos) instanceof UniversalCableBlockEntity neighborUni) {
                if (neighborUni.getSideMode(opp) == CableSideMode.DISABLED || !neighborUni.isEnergyChannelEnabled(opp)) {
                    return false;
                }
            }
            return true;
        }

        // 2. Any block exposing NeoForge Energy capability (sided with unsided null fallback)
        if (level instanceof Level lvl) {
            return lvl.getCapability(Capabilities.Energy.BLOCK, neighborPos, opp) != null
                    || lvl.getCapability(Capabilities.Energy.BLOCK, neighborPos, null) != null;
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
            level.updateNeighborsAt(pos, this);
        }
    }

    @Override
    public void onNeighborChange(BlockState state, LevelReader level, BlockPos pos, BlockPos neighbor) {
        super.onNeighborChange(state, level, pos, neighbor);
        if (level instanceof Level lvl && !lvl.isClientSide()) {
            lvl.invalidateCapabilities(pos);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess scheduledTick, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (level instanceof Level lvl && !lvl.isClientSide()) {
            lvl.invalidateCapabilities(pos);
        }
        return state.setValue(getPropertyForDirection(direction), canConnectTo(level, pos, direction));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof PowerCableBlockEntity cableBe) {
            cableBe.loadFromItem(stack);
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
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!player.isShiftKeyDown() && stack.getItem() instanceof WrenchItem) {
            if (!level.isClientSide()) {
                if (level.getBlockEntity(pos) instanceof PowerCableBlockEntity cableBe) {
                    Direction targetDir = getTargetDirection(pos, hitResult);
                    cableBe.cycleSideMode(targetDir, player);
                    level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.5F);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof PowerCableBlockEntity cableBe) {
                Direction targetDir = getTargetDirection(pos, hitResult);
                CableSideMode mode = cableBe.getSideMode(targetDir);
                player.sendSystemMessage(
                        Component.literal("Power Cable [")
                                .withStyle(ChatFormatting.DARK_AQUA)
                                .append(Component.literal(targetDir.getName().toUpperCase()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                                .append(Component.literal("]: "))
                                .append(Component.literal(mode.getDisplayName()).withStyle(mode.getColor(), ChatFormatting.BOLD))
                                .append(Component.literal(" | Buffer: " + String.format(Locale.US, "%,d / %,d FE", cableBe.getStoredEnergy(), cableBe.getEffectiveCapacity())).withStyle(ChatFormatting.YELLOW))
                );
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerCableBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof PowerCableBlockEntity cableBe) {
                cableBe.serverTick(lvl, pos, st);
            }
        };
    }
}
