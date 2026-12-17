package com.cosmicchew.terminalmod.item;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Centralised, side-effect-free FE charging for item stacks that live in a player's inventory,
 * armor slots, offhand, or Curios slots.
 *
 * <p><b>Why this exists:</b> charging through {@code ItemAccess.forPlayerSlot(...)} performs an
 * extract + insert "exchange" on the live player slot. For armor slots this briefly empties the slot,
 * re-validates {@code canEquip}, may push the updated copy back into the main inventory / drop it when
 * re-insertion fails, and force-broadcasts the whole inventory menu mid-tick. That caused the AIO Mek
 * Suit equip/unequip cycling, equip SFX spam, and cursor-race item duplication.
 *
 * <p>Every method here mutates the <i>existing</i> {@link ItemStack} instance in place
 * ({@code stack.set(...)} or {@link ItemAccess#forStack(ItemStack)}, which restores the component patch
 * onto the original stack on commit). The stack in the slot is never replaced, {@code setItemSlot} /
 * {@code setItemInHand} are never called, and nothing is written when the energy value would not change.
 * Vanilla's regular container sync delivers the updated components to the client.
 */
public final class EnergyChargeHelper {
    private EnergyChargeHelper() {}

    /**
     * Inserts up to {@code maxTransfer} FE into {@code stack} in place.
     * Must only be called on the logical server.
     *
     * @return the amount of FE actually accepted (0 if the stack is empty, full, or not rechargeable)
     */
    public static int chargeInPlace(ItemStack stack, int maxTransfer) {
        if (stack == null || stack.isEmpty() || maxTransfer <= 0) return 0;

        // Fast paths for terminalmod items: direct component math, no transaction or container wrapper.
        if (stack.getItem() instanceof TerminalItem) {
            return TerminalItem.receiveEnergy(stack, maxTransfer, false);
        }
        if (stack.getItem() instanceof AioMekArmorItem) {
            return AioMekArmorItem.addEnergy(stack, Math.min(maxTransfer, AioMekArmorItem.MAX_CHARGE_RATE));
        }
        if (stack.getItem() instanceof TacticalTabletItem) {
            return TacticalTabletItem.receiveEnergy(stack, maxTransfer);
        }

        // Generic NeoForge FE capability. ItemAccess.forStack mutates this exact stack instance on commit.
        try {
            EnergyHandler handler = ItemAccess.forStack(stack).getCapability(Capabilities.Energy.ITEM);
            if (handler == null) return 0;
            if (handler.getAmountAsLong() >= handler.getCapacityAsLong()) return 0;

            try (Transaction tx = Transaction.open(null)) {
                int accepted = handler.insert(maxTransfer, tx);
                if (accepted > 0) {
                    tx.commit();
                    return accepted;
                }
            }
        } catch (RuntimeException ignored) {
            return 0;
        }
        return 0;
    }

    /**
     * Returns true if {@code stack} exposes a rechargeable {@link Capabilities.Energy#ITEM} capability
     * (or is a {@link TerminalItem}).
     */
    public static boolean isValidChargeItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getItem() instanceof TerminalItem) return true;
        if (stack.getItem() instanceof TacticalTabletItem) return true;
        if (stack.getItem() instanceof PowerBankDriveItem pb) {
            return !pb.getTier().isCreative();
        }
        EnergyHandler itemEnergy = ItemAccess.forStack(stack).getCapability(Capabilities.Energy.ITEM);
        if (itemEnergy == null || itemEnergy.getCapacityAsLong() <= 0) return false;
        if (itemEnergy.getAmountAsLong() < itemEnergy.getCapacityAsLong()) {
            var parent = Transaction.getLifecycle() == Transaction.Lifecycle.OPEN
                    ? Transaction.getCurrentOpenedTransaction()
                    : null;
            try (Transaction tx = Transaction.open(parent)) {
                return itemEnergy.insert(1, tx) > 0;
            } catch (Throwable ignored) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns true if {@code stack} exposes a dischargeable {@link Capabilities.Energy#ITEM} capability
     * (or is a {@link TerminalItem}).
     */
    public static boolean isValidDrainItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getItem() instanceof TerminalItem) return true;
        if (stack.getItem() instanceof PowerBankDriveItem) return true;
        EnergyHandler itemEnergy = ItemAccess.forStack(stack).getCapability(Capabilities.Energy.ITEM);
        if (itemEnergy == null || itemEnergy.getCapacityAsLong() <= 0) return false;
        if (itemEnergy.getAmountAsLong() > 0) {
            var parent = Transaction.getLifecycle() == Transaction.Lifecycle.OPEN
                    ? Transaction.getCurrentOpenedTransaction()
                    : null;
            try (Transaction tx = Transaction.open(parent)) {
                return itemEnergy.extract(1, tx) > 0;
            } catch (Throwable ignored) {
                return false;
            }
        }
        return true;
    }

    /**
     * Shared implementation for {@code IItemExtension#shouldCauseReequipAnimation}: only animate when the
     * hotbar slot changed or the item type itself changed — never for energy / component-only updates.
     */
    public static boolean shouldReequip(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        if (slotChanged) return true;
        return !ItemStack.isSameItem(oldStack, newStack);
    }
}
