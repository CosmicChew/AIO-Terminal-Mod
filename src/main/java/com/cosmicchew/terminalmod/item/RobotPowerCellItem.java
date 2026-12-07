package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Modular, hot-swappable Power Cell for {@link com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity}.
 * Persists its charge in {@link ModDataComponents#STORED_ENERGY}.
 */
public class RobotPowerCellItem extends Item {
    private final RobotPowerCellTier tier;

    public RobotPowerCellItem(RobotPowerCellTier tier, Properties properties) {
        super(properties.stacksTo(1));
        this.tier = tier;
    }

    public RobotPowerCellTier getTier() {
        return tier;
    }

    public net.neoforged.neoforge.transfer.energy.EnergyHandler getEnergyHandler(
            net.neoforged.neoforge.transfer.access.ItemAccess itemAccess) {
        return new RobotPowerCellEnergyHandler(itemAccess, this.tier);
    }

    public static boolean isPowerCell(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof RobotPowerCellItem;
    }

    public static RobotPowerCellTier getTier(ItemStack stack) {
        if (stack.getItem() instanceof RobotPowerCellItem cell) {
            return cell.getTier();
        }
        return RobotPowerCellTier.LI_ION;
    }

    public static int getMaxEnergy(ItemStack stack) {
        if (stack.getItem() instanceof RobotPowerCellItem cell) {
            return cell.getTier().getMaxEnergy();
        }
        return 0;
    }

    public static int getStoredEnergy(ItemStack stack) {
        if (!isPowerCell(stack)) return 0;
        int max = getMaxEnergy(stack);
        int stored = stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
        return Mth.clamp(stored, 0, max);
    }

    public static void setStoredEnergy(ItemStack stack, int energy) {
        if (!isPowerCell(stack)) return;
        int clamped = Mth.clamp(energy, 0, getMaxEnergy(stack));
        stack.set(ModDataComponents.STORED_ENERGY.get(), clamped);
    }

    public static int receiveEnergy(ItemStack stack, int amount) {
        if (!isPowerCell(stack) || amount <= 0) return 0;
        int max = getMaxEnergy(stack);
        int current = getStoredEnergy(stack);
        int accepted = Math.min(amount, max - current);
        if (accepted > 0) {
            setStoredEnergy(stack, current + accepted);
        }
        return accepted;
    }

    public static int extractEnergy(ItemStack stack, int amount) {
        if (!isPowerCell(stack) || amount <= 0) return 0;
        int current = getStoredEnergy(stack);
        int extracted = Math.min(amount, current);
        if (extracted > 0) {
            setStoredEnergy(stack, current - extracted);
        }
        return extracted;
    }

    public static ItemStack createChargedCell(RobotPowerCellItem item) {
        ItemStack stack = new ItemStack(item);
        setStoredEnergy(stack, item.getTier().getMaxEnergy());
        return stack;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int max = tier.getMaxEnergy();
        if (max <= 0) return 0;
        return Math.round(13.0F * getStoredEnergy(stack) / (float) max);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float ratio = tier.getMaxEnergy() > 0 ? getStoredEnergy(stack) / (float) tier.getMaxEnergy() : 0.0F;
        if (ratio <= 0.03F) return 0xFFEF4444;
        return tier.getAccentColor();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        int stored = getStoredEnergy(stack);
        int max = tier.getMaxEnergy();
        float pct = max > 0 ? (stored * 100.0F) / max : 0.0F;

        tooltipAdder.accept(Component.literal(String.format(
                Locale.US, "Stored: %,d / %,d FE (%.1f%%)", stored, max, pct
        )).withStyle(pct <= 3.0F ? ChatFormatting.RED : ChatFormatting.AQUA));

        tooltipAdder.accept(Component.literal(String.format(
                Locale.US, "Active Runtime: %d min IRL (at 20 FE/t)", tier.getRuntimeMinutesIrl()
        )).withStyle(ChatFormatting.GRAY));

        tooltipAdder.accept(Component.literal(String.format(
                Locale.US, "Flight Speed: %.2fx | Placement: %s blk/s (%dt)",
                tier.getFlightSpeedMultiplier(), tier.getBlocksPerSecondLabel(), tier.getPlacementIntervalTicks()
        )).withStyle(ChatFormatting.GREEN));

        tooltipAdder.accept(Component.literal(String.format(
                Locale.US, "Max Charge Intake: %,d FE/t", tier.getMaxChargeIntake()
        )).withStyle(ChatFormatting.YELLOW));
    }
}
