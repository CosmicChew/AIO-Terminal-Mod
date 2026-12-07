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
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link com.cosmicchew.terminalmod.block.ReactorSteamPortBlock}.
 * Proxies Steam export and Heavy Water condensate return to the linked {@link NuclearReactorBlockEntity},
 * and actively pushes Superheated Steam into adjacent Fluid Pipes or Steam Turbine Ports.
 */
public class ReactorSteamPortBlockEntity extends AbstractPortBlockEntity<NuclearReactorBlockEntity> {
    public ReactorSteamPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REACTOR_STEAM_PORT_BLOCK_ENTITY.get(), pos, state);
    }

    @Nullable
    public NuclearReactorBlockEntity getController() {
        return getController(NuclearReactorBlockEntity.class);
    }

    @Nullable
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        NuclearReactorBlockEntity ctrl = getController();
        return ctrl != null ? ctrl.getSteamFluidHandler(side) : null;
    }

    public void serverTick(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        NuclearReactorBlockEntity ctrl = getController();
        if (ctrl == null || !ctrl.isMultiblockFormed() || ctrl.getSteamAmount() <= 0) return;

        FluidResource steamRes = FluidResource.of(ModFluids.SOURCES.get(FluidType.STEAM).get());
        for (Direction dir : Direction.values()) {
            int available = ctrl.getSteamAmount();
            if (available <= 0) break;
            BlockPos neighborPos = pos.relative(dir);
            if (!FtbSecurityCompat.canAutomateAt(level, pos, neighborPos)) continue;
            ResourceHandler<FluidResource> neighbor = level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, dir.getOpposite());
            if (neighbor == null) continue;
            int toPush = Math.min(available, 256_000);
            try (Transaction tx = Transaction.open(null)) {
                int accepted = neighbor.insert(steamRes, toPush, tx);
                if (accepted > 0) {
                    tx.commit();
                    ctrl.consumeSteam(accepted);
                }
            }
        }
    }
}
