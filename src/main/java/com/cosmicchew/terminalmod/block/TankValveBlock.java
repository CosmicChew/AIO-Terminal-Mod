package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TankValveBlockEntity;
import com.cosmicchew.terminalmod.block.multiblock.FluidTankMultiblock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class TankValveBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty FILL_LEVEL = IntegerProperty.create("fill_level", 0, 4);

    public TankValveBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(FILL_LEVEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILL_LEVEL);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(FILL_LEVEL, 0);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(pos) instanceof TankValveBlockEntity valveBe) {
            FluidTankBlockEntity ctrl = valveBe.getController();
            if (ctrl == null) ctrl = valveBe;
            long stored = ctrl.getStoredAmount();
            long cap = ctrl.getCapacity();
            if (cap <= 0 || stored <= 0) return 0;
            return (int) Math.min(15, Math.max(1, (stored * 15L) / cap));
        }
        return 0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof TankValveBlockEntity valveBe) {
            if (!level.isClientSide()) {
                FluidTankBlockEntity ctrl = valveBe.getController();
                if (ctrl == null) ctrl = valveBe;
                long bAmount = ctrl.getStoredAmount() / 1000L;
                long bCap = ctrl.getCapacity() / 1000L;
                long mBAmount = ctrl.getStoredAmount();
                long mBCap = ctrl.getCapacity();
                String fluidName = ctrl.getLockedFluid() == Fluids.EMPTY
                        ? "Empty"
                        : BuiltInRegistries.FLUID.getKey(ctrl.getLockedFluid()).getPath();
                String prefix = (ctrl.getMultiblockWidth() > 1 || ctrl.getMultiblockDepth() > 1 || ctrl.getMultiblockHeight() > 1)
                        ? "§3Fluid Pump (" + ctrl.getMultiblockWidth() + "x" + ctrl.getMultiblockDepth() + "x" + ctrl.getMultiblockHeight() + " Tank): "
                        : "§3Fluid Pump: ";
                String energyInfo = valveBe.getEnergyStored() > 0 ? " §e[⚡ " + valveBe.getEnergyStored() + " FE]§7" : "";
                player.sendSystemMessage(Component.literal(prefix
                        + "§b" + String.format(java.util.Locale.US, "%,d", mBAmount) + " §7/ §f"
                        + String.format(java.util.Locale.US, "%,d", mBCap) + " mB (§e" + bAmount + "/" + bCap + " B§7) [§e" + fluidName + "§7]" + energyInfo));
            }
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof TankValveBlockEntity valveBe) {
            ResourceHandler<FluidResource> handler = valveBe.getFluidResourceHandler(hitResult.getDirection());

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
                    FluidTankBlockEntity ctrl = valveBe.getController();
                    if (ctrl == null) ctrl = valveBe;
                    long bAmount = ctrl.getStoredAmount() / 1000L;
                    long bCap = ctrl.getCapacity() / 1000L;
                    String fluidName = ctrl.getLockedFluid() == Fluids.EMPTY
                            ? "Empty"
                            : BuiltInRegistries.FLUID.getKey(ctrl.getLockedFluid()).getPath();
                    player.sendSystemMessage(Component.literal("§3Fluid Pump: §b" + bAmount + " §7/ §f" + bCap + " Buckets §7[§e" + fluidName + "§7]"));
                }
                level.updateNeighborsAt(pos, this);
                return InteractionResult.SUCCESS;
            }

            // Inspect contents when clicking without a fluid container (container handling is done via FluidUtil above)
            if (handler != null && !player.isShiftKeyDown() && ItemAccess.forStack(stack).oneByOne().getCapability(Capabilities.Fluid.ITEM) == null) {
                if (!level.isClientSide()) {
                    FluidTankBlockEntity ctrl = valveBe.getController();
                    if (ctrl == null) ctrl = valveBe;
                    long bAmount = ctrl.getStoredAmount() / 1000L;
                    long bCap = ctrl.getCapacity() / 1000L;
                    String fluidName = ctrl.getLockedFluid() == Fluids.EMPTY ? "Empty" : new FluidStack(ctrl.getLockedFluid(), 1).getHoverName().getString();
                    player.sendSystemMessage(Component.literal("§3Fluid Pump: §b" + bAmount + " §7/ §f" + bCap + " Buckets §7[§e" + fluidName + "§7]"))
;
                }
                return InteractionResult.SUCCESS;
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
        return List.of(new ItemStack(this));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof TankValveBlockEntity valveBe) {
                valveBe.loadFromItem(stack);
            }
            FluidTankMultiblock.onTankPlaced(level, pos);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TankValveBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) {
            return null;
        }
        return blockEntityType == ModBlockEntities.TANK_VALVE_BLOCK_ENTITY.get()
                ? (lvl, p, s, be) -> ((TankValveBlockEntity) be).tick(lvl, p, s)
                : null;
    }
}
