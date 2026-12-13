package com.cosmicchew.terminalmod.storage.network;

import com.cosmicchew.terminalmod.block.entity.BasicCrusherBlockEntity;
import com.cosmicchew.terminalmod.block.entity.InductionCrusherBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ItemPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import org.jetbrains.annotations.Nullable;

public class AttachedStorageBus {
    private final BlockPos pipePos;
    private final BlockPos targetPos;
    private final Direction targetSide;
    private final @Nullable IItemConduit conduit;
    private long lastHash = 0;
    private boolean valid = true;

    public AttachedStorageBus(BlockPos pipePos, BlockPos targetPos, Direction targetSide, @Nullable IItemConduit conduit) {
        this.pipePos = pipePos;
        this.targetPos = targetPos;
        this.targetSide = targetSide;
        this.conduit = conduit;
    }

    public BlockPos getPipePos() {
        return pipePos;
    }

    public BlockPos getTargetPos() {
        return targetPos;
    }

    public Direction getTargetSide() {
        return targetSide;
    }

    public @Nullable IItemConduit getConduit() {
        return conduit;
    }

    public @Nullable IItemConduit getConduit(@Nullable Level level) {
        if (level != null && pipePos != null && level.isLoaded(pipePos)) {
            BlockEntity be = level.getBlockEntity(pipePos);
            if (be instanceof IItemConduit c) {
                return c;
            }
        }
        return conduit;
    }

    public @Nullable ItemPipeBlockEntity getPipeBe() {
        return conduit instanceof ItemPipeBlockEntity p ? p : null;
    }

    public boolean isValid() {
        return valid;
    }

    public void setValid(boolean valid) {
        this.valid = valid;
    }

    /**
     * Returns the direct NeoForge Transfer API ResourceHandler for transaction-safe item access.
     * Crusher block entities expose an output-only ResourceHandler (read & extract only; reject deposits).
     */
    @Nullable
    public ResourceHandler<ItemResource> getResourceHandler(Level level) {
        if (level == null || !level.isLoaded(targetPos)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(targetPos);
        if (be instanceof TerminalBlockEntity || be instanceof IItemConduit) {
            // Safety: Skip self-referencing grid inventories and conduit nodes
            return null;
        }
        if (be instanceof BasicCrusherBlockEntity basic) {
            return new CrusherOutputItemHandler(basic, BasicCrusherBlockEntity.SLOT_OUTPUT);
        }
        if (be instanceof InductionCrusherBlockEntity induction) {
            return new CrusherOutputItemHandler(induction, InductionCrusherBlockEntity.SLOT_OUTPUT);
        }

        ResourceHandler<ItemResource> resHandler = level.getCapability(Capabilities.Item.BLOCK, targetPos, targetSide);
        if (resHandler != null) {
            return resHandler;
        }
        if (be instanceof WorldlyContainer worldly) {
            return new WorldlyContainerWrapper(worldly, targetSide);
        }
        if (be instanceof Container container) {
            return VanillaContainerWrapper.of(container);
        }
        return null;
    }

    public boolean shouldTransfer(ItemStack stack) {
        return shouldTransfer(stack, null);
    }

    public boolean shouldTransfer(ItemStack stack, @Nullable Level level) {
        IItemConduit c = getConduit(level);
        if (c != null) {
            return c.shouldTransferItem(targetSide.getOpposite(), stack);
        }
        return true;
    }

    public boolean isConduitAccessible(@Nullable Level level) {
        IItemConduit c = getConduit(level);
        return c == null || (c.canConductItems()
                && c.canConnectItemSide(targetSide.getOpposite())
                && c.canIndexSideAsStorage(targetSide.getOpposite()));
    }

    public boolean checkAndUpdateHash(Level level) {
        if (!isConduitAccessible(level)) {
            if (valid) {
                valid = false;
                return true;
            }
            return false;
        }
        ResourceHandler<ItemResource> handler = getResourceHandler(level);
        if (handler == null) {
            if (valid) {
                valid = false;
                return true;
            }
            return false;
        }
        valid = true;
        long currentHash = computeHash(handler);
        if (currentHash != lastHash) {
            lastHash = currentHash;
            return true;
        }
        return false;
    }

    public static long computeHash(ResourceHandler<ItemResource> handler) {
        if (handler == null) return 0;
        long hash = 1;
        int slots = handler.size();
        hash = 31 * hash + slots;
        for (int i = 0; i < slots; i++) {
            ItemResource res = handler.getResource(i);
            long amount = handler.getAmountAsLong(i);
            if (!res.isEmpty() && amount > 0L) {
                hash = 31 * hash + i;
                hash = 31 * hash + res.hashCode();
                hash = 31 * hash + Long.hashCode(amount);
            }
        }
        return hash;
    }
}
