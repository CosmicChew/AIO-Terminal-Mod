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

public class ReactorPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controllerPos;

    public ReactorPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REACTOR_PORT_BLOCK_ENTITY.get(), pos, state);
    }

    public void setControllerPos(@Nullable BlockPos pos) {
        this.controllerPos = pos;
        setChanged();
    }

    @Nullable
    public BlockPos getControllerPos() {
        return controllerPos;
    }

    @Nullable
    public NuclearReactorBlockEntity getController() {
        if (level == null || controllerPos == null || !level.isLoaded(controllerPos)) return null;
        if (level.getBlockEntity(controllerPos) instanceof NuclearReactorBlockEntity reactor) {
            return reactor;
        }
        return null;
    }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        NuclearReactorBlockEntity ctrl = getController();
        return ctrl != null ? ctrl.getEnergyHandler(side) : null;
    }

    @Nullable
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        NuclearReactorBlockEntity ctrl = getController();
        return ctrl != null ? ctrl.getFluidResourceHandler(side) : null;
    }

    @Nullable
    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        NuclearReactorBlockEntity ctrl = getController();
        return ctrl != null ? ctrl.getItemResourceHandler(side) : null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (controllerPos != null) {
            output.putLong("ControllerPos", controllerPos.asLong());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        long raw = input.getLongOr("ControllerPos", Long.MIN_VALUE);
        this.controllerPos = (raw != Long.MIN_VALUE) ? BlockPos.of(raw) : null;
    }
}