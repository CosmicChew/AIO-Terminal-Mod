package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

/**
 * Port BlockEntity for {@code aio_elevator_input_port} and {@code aio_heavy_water_cooling_manifold}.
 * Delegates Energy, Fluid, and Item capabilities to the linked {@link AioSpaceElevatorControllerBlockEntity}.
 */
public class AioElevatorPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controllerPos = null;

    public AioElevatorPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIO_ELEVATOR_PORT_BE.get(), pos, state);
    }

    public void setControllerPos(@Nullable BlockPos pos) {
        this.controllerPos = pos != null ? pos.immutable() : null;
        setChanged();
    }

    @Nullable
    private AioSpaceElevatorControllerBlockEntity getController() {
        if (level == null || controllerPos == null) return null;
        if (level.getBlockEntity(controllerPos) instanceof AioSpaceElevatorControllerBlockEntity ctrl) {
            return ctrl;
        }
        return null;
    }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        var ctrl = getController();
        return ctrl != null ? ctrl.getEnergyHandler(side) : null;
    }

    @Nullable
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        var ctrl = getController();
        return ctrl != null ? ctrl.getFluidResourceHandler(side) : null;
    }

    @Nullable
    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        var ctrl = getController();
        return ctrl != null ? ctrl.getItemResourceHandler(side) : null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (controllerPos != null) output.putLong("CtrlPos", controllerPos.asLong());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        long p = input.getLongOr("CtrlPos", Long.MIN_VALUE);
        this.controllerPos = p != Long.MIN_VALUE ? BlockPos.of(p) : null;
    }
}
