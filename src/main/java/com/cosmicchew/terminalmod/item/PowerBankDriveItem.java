package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.transfer.access.ItemAccess;

import java.util.UUID;
import java.util.function.Consumer;

public class PowerBankDriveItem extends Item {
    private final DriveTier tier;

    public PowerBankDriveItem(Properties properties, DriveTier tier) {
        super(properties);
        this.tier = tier;
    }

    public DriveTier getTier() {
        return tier;
    }

    public long getCapacity() {
        return tier.getEnergyCapacity();
    }

    public int getTransferRate() {
        return tier.getEnergyTransferRate();
    }

    public PowerBankEnergyHandler getEnergyHandler(ItemAccess itemAccess) {
        return new PowerBankEnergyHandler(itemAccess, tier);
    }

    public static long getStoredEnergy(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof PowerBankDriveItem drive)) {
            return 0L;
        }
        if (drive.tier.isCreative()) {
            return Long.MAX_VALUE;
        }
        return stack.getOrDefault(ModDataComponents.STORED_ENERGY_LONG.get(), 0L);
    }

    public static void setStoredEnergy(ItemStack stack, long amount) {
        if (stack.isEmpty() || !(stack.getItem() instanceof PowerBankDriveItem drive)) {
            return;
        }
        if (drive.tier.isCreative()) {
            return;
        }
        long clamped = Math.max(0L, Math.min(amount, drive.getCapacity()));
        stack.set(ModDataComponents.STORED_ENERGY_LONG.get(), clamped);
    }

    public static int receiveEnergy(ItemStack stack, int maxReceive, boolean simulate) {
        if (stack.isEmpty() || maxReceive <= 0 || !(stack.getItem() instanceof PowerBankDriveItem drive)) {
            return 0;
        }
        if (drive.tier.isCreative()) {
            return maxReceive;
        }
        long current = getStoredEnergy(stack);
        long space = Math.max(0L, drive.getCapacity() - current);
        int toAdd = (int) Math.min((long) maxReceive, Math.min(space, (long) drive.getTransferRate()));
        if (toAdd > 0 && !simulate) {
            setStoredEnergy(stack, current + toAdd);
        }
        return toAdd;
    }

    public static int extractEnergy(ItemStack stack, int maxExtract, boolean simulate) {
        if (stack.isEmpty() || maxExtract <= 0 || !(stack.getItem() instanceof PowerBankDriveItem drive)) {
            return 0;
        }
        if (drive.tier.isCreative()) {
            return maxExtract;
        }
        long current = getStoredEnergy(stack);
        int toExtract = (int) Math.min((long) maxExtract, Math.min(current, (long) drive.getTransferRate()));
        if (toExtract > 0 && !simulate) {
            setStoredEnergy(stack, current - toExtract);
        }
        return toExtract;
    }

    public static UUID getOrCreateUUID(ItemStack driveStack) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof PowerBankDriveItem)) {
            return null;
        }
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        String str = tag.getStringOr("DriveUUID", "");
        if (!str.isEmpty()) {
            try {
                return UUID.fromString(str);
            } catch (IllegalArgumentException ignored) {}
        }
        UUID newId = UUID.randomUUID();
        tag.putString("DriveUUID", newId.toString());
        driveStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return newId;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !tier.isCreative() && getStoredEnergy(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        if (tier.isCreative()) return 13;
        long stored = getStoredEnergy(stack);
        long cap = Math.max(1L, getCapacity());
        return Math.round((float) Math.min(stored, cap) * 13.0F / (float) cap);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x00E5FF; // High-tech cyan
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        String capacityLabel = formatCapacityLabel(tier);
        String tierHeader = "Power Bank Drive - " + tier.getDisplayName() + " Tier (" + capacityLabel + ")";
        tooltipAdder.accept(Component.literal(tierHeader)
                .withStyle(tier.getFormatting()).withStyle(ChatFormatting.BOLD));

        UUID driveUuid = getOrCreateUUID(stack);
        if (driveUuid != null) {
            String shortId = driveUuid.toString().substring(0, 8).toUpperCase();
            tooltipAdder.accept(Component.literal("Drive ID: #" + shortId)
                    .withStyle(ChatFormatting.DARK_AQUA));
        }

        if (tier.isCreative()) {
            tooltipAdder.accept(Component.literal("Capacity: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Infinite FE").withStyle(ChatFormatting.LIGHT_PURPLE)));
            tooltipAdder.accept(Component.literal("Max I/O: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Unlimited FE/t").withStyle(ChatFormatting.YELLOW)));
        } else {
            long stored = getStoredEnergy(stack);
            long cap = getCapacity();
            double pct = cap > 0 ? ((double) stored / (double) cap) * 100.0 : 0.0;

            tooltipAdder.accept(Component.literal("Stored Energy: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(String.format(java.util.Locale.US, "%,d / %,d FE", stored, cap))
                            .withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(String.format(java.util.Locale.US, " (%.1f%%)", pct))
                            .withStyle(pct > 0 ? ChatFormatting.GREEN : ChatFormatting.RED)));

            tooltipAdder.accept(Component.literal("Max I/O Rate: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(String.format(java.util.Locale.US, "%,d FE/t", getTransferRate()))
                            .withStyle(ChatFormatting.YELLOW)));

            long rf = stored;
            long j = (long) (stored * 2.5);
            long ae = stored / 2L;
            tooltipAdder.accept(Component.literal("Equivalents: ")
                    .withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal(String.format(java.util.Locale.US, "%,d RF | %,d J | %,d AE", rf, j, ae))
                            .withStyle(ChatFormatting.DARK_GRAY)));
        }

        tooltipAdder.accept(Component.literal("• Compatible with Terminal & Drive Bay").withStyle(ChatFormatting.GRAY));
    }

    private static String formatCapacityLabel(DriveTier tier) {
        long cap = tier.getEnergyCapacity();
        if (tier.isCreative()) return "∞";
        if (cap >= 1_000_000_000L) return (cap / 1_000_000_000L) + "B FE";
        if (cap >= 1_000_000L) return (cap / 1_000_000L) + "M FE";
        if (cap >= 1_000L) return (cap / 1_000L) + "K FE";
        return cap + " FE";
    }
}
