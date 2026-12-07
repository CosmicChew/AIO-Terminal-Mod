package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import org.jetbrains.annotations.Nullable;

public class PowerBankPortBlockEntity extends AbstractPortBlockEntity<PowerBankBlockEntity> {
    public PowerBankPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POWER_BANK_PORT_BLOCK_ENTITY.get(), pos, state);
    }

    @Nullable
    public PowerBankBlockEntity getController() {
        return getController(PowerBankBlockEntity.class);
    }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        PowerBankBlockEntity ctrl = getController();
        return ctrl != null ? ctrl.getEnergyHandler(side) : null;
    }
}
