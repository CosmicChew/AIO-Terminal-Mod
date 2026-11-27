package com.cosmicchew.terminalmod.wireless;

import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.compat.CuriosCompat;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.item.WirelessCardItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;

public class WirelessChargingManager {

    public static final int TICK_INTERVAL = 10;
    public static final int SAFETY_RESERVE_FE = 1000;

    public static void tickPlayer(ServerPlayer player) {
        if (!ServerConfig.isWirelessChargingEnabled()) return;
        if (player.tickCount % TICK_INTERVAL != 0) return;

        // 1. Collect all HandheldTerminalItem instances from inventory and Curios
        List<ItemStack> terminalStacks = new ArrayList<>();

        // Standard inventory, hotbar, offhand
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof TerminalItem) {
                terminalStacks.add(stack);
            }
        }

        // Dedicated "terminal" Curios slot and other Curios slots
        if (ModList.get().isLoaded("curios")) {
            for (ItemStack curioTerminal : CuriosCompat.getTerminalSlotCurios(player)) {
                if (curioTerminal.getItem() instanceof TerminalItem && !containsStack(terminalStacks, curioTerminal)) {
                    terminalStacks.add(curioTerminal);
                }
            }
            for (ItemStack curioTerminal : CuriosCompat.getEquippedTerminals(player)) {
                if (!containsStack(terminalStacks, curioTerminal)) {
                    terminalStacks.add(curioTerminal);
                }
            }
        }

        // 2. Discover linked card target carried by player (if any)
        CardTarget playerCarriedTarget = findFirstLinkedCardOnPlayer(player);

        // 3. Process each Handheld Terminal
        for (ItemStack terminalStack : terminalStacks) {
            int currentEnergy = TerminalItem.getEnergy(terminalStack);
            int maxEnergy = TerminalItem.getMaxEnergy(terminalStack);
            if (currentEnergy >= maxEnergy) continue;

            // Determine target Terminal Block
            CardTarget target = resolveTerminalTarget(terminalStack, player, playerCarriedTarget);
            if (target == null) continue;

            // Check dimension permission
            boolean sameDim = player.level().dimension().equals(target.dimension);
            if (!sameDim && !ServerConfig.isAllowCrossDimensionalHandheld()) {
                continue;
            }

            // Check maximum wireless distance
            int maxRange = ServerConfig.getMaxWirelessRange();
            if (maxRange > 0) {
                if (!sameDim) continue;
                if (player.blockPosition().distSqr(target.pos) > (double) maxRange * maxRange) {
                    continue;
                }
            }

            // Resolve target ServerLevel
            if (player.level().getServer() == null) continue;
            ServerLevel targetLevel = player.level().getServer().getLevel(target.dimension);
            if (targetLevel == null) continue;

            // Ensure chunk is loaded if cross-dimensional or remote loading is allowed
            if (!targetLevel.isLoaded(target.pos)) {
                if (ServerConfig.isAllowCrossDimensionalHandheld()) {
                    targetLevel.getChunkSource().getChunk(target.pos.getX() >> 4, target.pos.getZ() >> 4, ChunkStatus.FULL, true);
                } else {
                    continue;
                }
            }

            if (!(targetLevel.getBlockEntity(target.pos) instanceof TerminalBlockEntity terminalBe)) {
                continue;
            }

            // Verify the Terminal Block has a Wireless Chip installed or the Handheld has one installed
            boolean hasChip = terminalBe.hasWirelessChip() || terminalBe.isWirelessLinked()
                    || hasInternalWirelessCard(terminalStack, player.level().registryAccess())
                    || (playerCarriedTarget != null);
            if (!hasChip) continue;

            // Verify safety reserve in Terminal Block (never drain below 1,000 FE)
            int stored = terminalBe.getStoredEnergy();
            if (ServerConfig.isRequirePower() && stored <= SAFETY_RESERVE_FE) {
                continue;
            }

            int ratePerTick = ServerConfig.getWirelessChargeRateFePerTick();
            int cycleBudget = ratePerTick * TICK_INTERVAL;
            int availableFe = ServerConfig.isRequirePower()
                    ? Math.min(cycleBudget, stored - SAFETY_RESERVE_FE)
                    : cycleBudget;

            if (availableFe <= 0) continue;

            int needed = maxEnergy - currentEnergy;
            int toTransfer = Math.min(needed, availableFe);
            int received = TerminalItem.receiveEnergy(terminalStack, toTransfer, false);

            if (received > 0) {
                if (ServerConfig.isRequirePower()) {
                    terminalBe.consumeEnergy(received);
                }
                int ratePerSec = Math.max(1, received / TICK_INTERVAL);
                terminalBe.recordWirelessCharging(ratePerSec, player.level().getGameTime());
                terminalBe.setChanged();
                targetLevel.sendBlockUpdated(target.pos, terminalBe.getBlockState(), terminalBe.getBlockState(), 3);
            }
        }

        // 4. Also wirelessly charge other FE-storing items carried by player if linked terminal has remaining power
        if (playerCarriedTarget != null) {
            chargeOtherPlayerItems(player, playerCarriedTarget);
        }
    }

    private static boolean containsStack(List<ItemStack> list, ItemStack item) {
        for (ItemStack s : list) {
            if (s == item) return true;
        }
        return false;
    }

    private static boolean hasInternalWirelessCard(ItemStack terminalStack, net.minecraft.core.HolderLookup.Provider registries) {
        CustomData cd = terminalStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = cd.copyTag();
        if (tag.contains("WirelessCard")) {
            CompoundTag wTag = tag.getCompound("WirelessCard").orElse(new CompoundTag());
            ItemStack card = TerminalItem.loadItem(wTag, "Item", registries);
            return !card.isEmpty() && card.getItem() instanceof WirelessCardItem && WirelessCardItem.isLinked(card);
        }
        return false;
    }

    private static CardTarget resolveTerminalTarget(ItemStack terminalStack, ServerPlayer player, CardTarget fallbackTarget) {
        CustomData cd = terminalStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = cd.copyTag();

        // 1. Internal installed Wireless Card
        if (tag.contains("WirelessCard")) {
            CompoundTag wTag = tag.getCompound("WirelessCard").orElse(new CompoundTag());
            ItemStack card = TerminalItem.loadItem(wTag, "Item", player.level().registryAccess());
            if (!card.isEmpty() && WirelessCardItem.isLinked(card)) {
                BlockPos pos = WirelessCardItem.getLinkedPos(card);
                ResourceKey<Level> dim = WirelessCardItem.getLinkedDimension(card);
                if (pos != null && dim != null) {
                    return new CardTarget(pos, dim);
                }
            }
        }

        // 2. Direct linking on Handheld Terminal
        if (tag.contains("LinkedBlockPos") && tag.contains("LinkedDimension")) {
            BlockPos pos = BlockPos.of(tag.getLongOr("LinkedBlockPos", 0L));
            String dimStr = tag.getStringOr("LinkedDimension", "");
            if (!dimStr.isEmpty()) {
                ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimStr));
                return new CardTarget(pos, dim);
            }
        }

        // 3. Fallback to player's carried linked card
        return fallbackTarget;
    }

    private static CardTarget findFirstLinkedCardOnPlayer(ServerPlayer player) {
        // Player inventory
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof WirelessCardItem && WirelessCardItem.isLinked(stack)) {
                BlockPos pos = WirelessCardItem.getLinkedPos(stack);
                ResourceKey<Level> dim = WirelessCardItem.getLinkedDimension(stack);
                if (pos != null && dim != null) {
                    return new CardTarget(pos, dim);
                }
            }
        }

        // Curios slots
        if (ModList.get().isLoaded("curios")) {
            for (ItemStack curio : CuriosCompat.getAllCurios(player)) {
                if (!curio.isEmpty() && curio.getItem() instanceof WirelessCardItem && WirelessCardItem.isLinked(curio)) {
                    BlockPos pos = WirelessCardItem.getLinkedPos(curio);
                    ResourceKey<Level> dim = WirelessCardItem.getLinkedDimension(curio);
                    if (pos != null && dim != null) {
                        return new CardTarget(pos, dim);
                    }
                }
            }
        }

        return null;
    }

    private static void chargeOtherPlayerItems(ServerPlayer player, CardTarget target) {
        if (player.level().getServer() == null) return;
        ServerLevel targetLevel = player.level().getServer().getLevel(target.dimension);
        if (targetLevel == null || !targetLevel.isLoaded(target.pos)) return;

        if (!(targetLevel.getBlockEntity(target.pos) instanceof TerminalBlockEntity terminalBe)) return;
        if (!terminalBe.hasWirelessChip() && !terminalBe.isWirelessLinked()) return;

        int stored = terminalBe.getStoredEnergy();
        if (ServerConfig.isRequirePower() && stored <= SAFETY_RESERVE_FE) return;

        int ratePerTick = ServerConfig.getWirelessChargeRateFePerTick();
        int cycleBudget = ratePerTick * TICK_INTERVAL;
        int availableFe = ServerConfig.isRequirePower()
                ? Math.min(cycleBudget, stored - SAFETY_RESERVE_FE)
                : cycleBudget;

        if (availableFe <= 0) return;

        List<ItemStack> candidates = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && !(stack.getItem() instanceof TerminalItem)) {
                candidates.add(stack);
            }
        }
        if (ModList.get().isLoaded("curios")) {
            for (ItemStack curio : CuriosCompat.getAllCurios(player)) {
                if (!curio.isEmpty() && !(curio.getItem() instanceof TerminalItem)) {
                    candidates.add(curio);
                }
            }
        }

        int totalTransferred = 0;
        for (ItemStack candidate : candidates) {
            if (availableFe <= 0) break;
            int charged = chargeItemEnergy(candidate, availableFe);
            if (charged > 0) {
                availableFe -= charged;
                totalTransferred += charged;
            }
        }

        if (totalTransferred > 0) {
            if (ServerConfig.isRequirePower()) {
                terminalBe.consumeEnergy(totalTransferred);
            }
            int ratePerSec = Math.max(1, totalTransferred / TICK_INTERVAL);
            terminalBe.recordWirelessCharging(ratePerSec, player.level().getGameTime());
            terminalBe.setChanged();
            targetLevel.sendBlockUpdated(target.pos, terminalBe.getBlockState(), terminalBe.getBlockState(), 3);
        }
    }

    private static int chargeItemEnergy(ItemStack stack, int maxAmount) {
        if (stack.isEmpty() || maxAmount <= 0) return 0;
        ItemAccess itemAccess = ItemAccess.forStack(stack);
        EnergyHandler itemEnergy = itemAccess.getCapability(Capabilities.Energy.ITEM);
        if (itemEnergy != null) {
            try (Transaction tx = Transaction.open(null)) {
                int accepted = itemEnergy.insert(maxAmount, tx);
                if (accepted > 0) {
                    tx.commit();
                    return accepted;
                }
            }
        }
        return 0;
    }

    public record CardTarget(BlockPos pos, ResourceKey<Level> dimension) {}
}
