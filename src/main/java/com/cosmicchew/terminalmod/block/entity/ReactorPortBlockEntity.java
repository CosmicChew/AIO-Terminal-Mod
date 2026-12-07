package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

public class ReactorPortBlockEntity extends AbstractPortBlockEntity<NuclearReactorBlockEntity> {
    public ReactorPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REACTOR_PORT_BLOCK_ENTITY.get(), pos, state);
    }

    @Nullable
    public NuclearReactorBlockEntity getController() {
        return getController(NuclearReactorBlockEntity.class);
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
}
