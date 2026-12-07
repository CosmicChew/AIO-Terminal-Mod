package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.material.FluidType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link com.cosmicchew.terminalmod.block.SteamTurbinePortBlock}.
 * Proxies Steam input / Condensate output and FE export to the linked {@link SteamTurbineControllerBlockEntity}.
 */
public class SteamTurbinePortBlockEntity extends AbstractPortBlockEntity<SteamTurbineControllerBlockEntity> {
    public SteamTurbinePortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_TURBINE_PORT_BLOCK_ENTITY.get(), pos, state);
    }

    @Nullable
    public SteamTurbineControllerBlockEntity getController() {
        return getController(SteamTurbineControllerBlockEntity.class);
    }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        SteamTurbineControllerBlockEntity ctrl = getController();
        return ctrl != null ? ctrl.getEnergyHandler(side) : null;
    }

    @Nullable
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        SteamTurbineControllerBlockEntity ctrl = getController();
        return ctrl != null ? ctrl.getFluidResourceHandler(side) : null;
    }

    public void serverTick(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        SteamTurbineControllerBlockEntity ctrl = getController();
        if (ctrl == null || !ctrl.isFormed()) return;

        // Export Condensed Heavy Water back to adjacent pipes / Reactor Steam Ports
        int condensate = ctrl.getCondensateAmount();
        if (condensate > 0) {
            FluidResource hwRes = FluidResource.of(ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get());
            for (Direction dir : Direction.values()) {
                int avail = ctrl.getCondensateAmount();
                if (avail <= 0) break;
                BlockPos neighborPos = pos.relative(dir);
                if (!FtbSecurityCompat.canAutomateAt(level, pos, neighborPos)) continue;
                ResourceHandler<FluidResource> neighbor = level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, dir.getOpposite());
                if (neighbor == null) continue;
                int toPush = Math.min(avail, 1000);
                try (Transaction tx = Transaction.open(null)) {
                    int accepted = neighbor.insert(hwRes, toPush, tx);
                    if (accepted > 0) {
                        tx.commit();
                        ctrl.consumeCondensate(accepted);
                    }
                }
            }
        }
    }
}
