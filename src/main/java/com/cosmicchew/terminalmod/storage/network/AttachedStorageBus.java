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
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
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

    @Nullable
    public IItemHandler getHandler(Level level) {
        if (level == null || !level.isLoaded(targetPos)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(targetPos);
        if (be instanceof TerminalBlockEntity || be instanceof IItemConduit) {
            // Safety: Skip self-referencing grid inventories and conduit nodes
            return null;
        }

        // Explicit handling for Basic Crusher and Induction Crusher:
        // Terminal network ONLY interacts with the Output slot (read & extract only; reject deposits).
        if (be instanceof BasicCrusherBlockEntity basic) {
            return new CrusherOutputItemHandler(basic, BasicCrusherBlockEntity.SLOT_OUTPUT);
        }
        if (be instanceof InductionCrusherBlockEntity induction) {
            return new CrusherOutputItemHandler(induction, InductionCrusherBlockEntity.SLOT_OUTPUT);
        }

        ResourceHandler<ItemResource> resHandler = level.getCapability(Capabilities.Item.BLOCK, targetPos, targetSide);
        if (resHandler != null) {
            return IItemHandler.of(resHandler);
        }
        if (be instanceof Container container) {
            return new InvWrapper(container);
        }
        return null;
    }

    /**
     * Returns the direct NeoForge Transfer API ResourceHandler for transaction-safe item transfers,
     * avoiding ItemResourceHandlerAdapter (which opens root transactions internally).
     * Returns null for Crusher block entities (which use CrusherOutputItemHandler for output-only access).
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
        if (be instanceof BasicCrusherBlockEntity || be instanceof InductionCrusherBlockEntity) {
            return null;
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
        IItemHandler handler = getHandler(level);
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

    public static long computeHash(IItemHandler handler) {
        if (handler == null) return 0;
        long hash = 1;
        int slots = handler.getSlots();
        hash = 31 * hash + slots;
        for (int i = 0; i < slots; i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                hash = 31 * hash + i;
                hash = 31 * hash + ItemStack.hashItemAndComponents(stack);
                hash = 31 * hash + stack.getCount();
            }
        }
        return hash;
    }
}
