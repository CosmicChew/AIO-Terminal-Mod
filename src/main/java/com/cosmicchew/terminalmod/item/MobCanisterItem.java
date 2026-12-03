package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Locale;
import java.util.function.Consumer;

public class MobCanisterItem extends Item {
    private final MobGrindType mobType;

    public MobCanisterItem(MobGrindType mobType, Properties properties) {
        super(properties);
        this.mobType = mobType;
    }

    public MobGrindType getMobType() {
        return mobType;
    }

    public int getMaxDurability() {
        return Math.max(1, mobType.getMaxCanisterDurability());
    }

    public static int getMaxDurability(ItemStack stack) {
        if (stack.getItem() instanceof MobCanisterItem canister) {
            return canister.getMaxDurability();
        }
        return 1;
    }

    public static int getDamageUsed(ItemStack stack) {
        if (!(stack.getItem() instanceof MobCanisterItem)) {
            return 0;
        }
        int max = getMaxDurability(stack);
        int raw = stack.getOrDefault(ModDataComponents.CANISTER_DAMAGE.get(), 0);
        return Math.clamp(raw, 0, max);
    }

    public static int getRemainingDurability(ItemStack stack) {
        if (!(stack.getItem() instanceof MobCanisterItem)) {
            return 0;
        }
        return Math.max(0, getMaxDurability(stack) - getDamageUsed(stack));
    }

    public static boolean isDepleted(ItemStack stack) {
        return stack.getItem() instanceof MobCanisterItem && getRemainingDurability(stack) <= 0;
    }

    public static boolean isDamagedCanister(ItemStack stack) {
        return stack.getItem() instanceof MobCanisterItem && getDamageUsed(stack) > 0;
    }

    public static void setDamageUsed(ItemStack stack, int damageUsed) {
        if (!(stack.getItem() instanceof MobCanisterItem)) {
            return;
        }
        int clamped = Math.clamp(damageUsed, 0, getMaxDurability(stack));
        if (clamped <= 0) {
            stack.remove(ModDataComponents.CANISTER_DAMAGE.get());
        } else {
            stack.set(ModDataComponents.CANISTER_DAMAGE.get(), clamped);
        }
    }

    public static void consumeDurability(ItemStack stack, int amount) {
        if (amount <= 0 || !(stack.getItem() instanceof MobCanisterItem)) {
            return;
        }
        setDamageUsed(stack, getDamageUsed(stack) + amount);
    }

    public static void restoreDurability(ItemStack stack, int amount) {
        if (amount <= 0 || !(stack.getItem() instanceof MobCanisterItem)) {
            return;
        }
        setDamageUsed(stack, getDamageUsed(stack) - amount);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getDamageUsed(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int max = getMaxDurability(stack);
        int remaining = getRemainingDurability(stack);
        return Math.clamp(Math.round(13.0F * (float) remaining / (float) max), 0, 13);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int max = getMaxDurability(stack);
        int remaining = getRemainingDurability(stack);
        if (remaining <= 0) {
            return 0xFF3333;
        }
        float ratio = Math.clamp((float) remaining / (float) max, 0.0F, 1.0F);
        return Mth.hsvToRgb(ratio / 3.0F, 1.0F, 1.0F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        int max = getMaxDurability(stack);
        int remaining = getRemainingDurability(stack);
        boolean depleted = remaining <= 0;
        float ratio = max > 0 ? (float) remaining / (float) max : 0.0F;

        if (depleted) {
            tooltipAdder.accept(Component.literal("DEPLETED - Recharge with " + mobType.getDisplayName() + " Essence")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            tooltipAdder.accept(Component.literal(String.format(Locale.US, "Durability: 0 / %,d (%s Tier)", max, mobType.getTierLabel()))
                    .withStyle(ChatFormatting.RED));
        } else {
            tooltipAdder.accept(Component.literal("Sealed " + mobType.getDisplayName() + " Canister")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            ChatFormatting durColor = ratio > 0.5F ? ChatFormatting.GREEN : (ratio > 0.2F ? ChatFormatting.YELLOW : ChatFormatting.RED);
            tooltipAdder.accept(Component.literal("Durability: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(String.format(Locale.US, "%,d / %,d", remaining, max)).withStyle(durColor))
                    .append(Component.literal(" (" + mobType.getTierLabel() + ")").withStyle(ChatFormatting.DARK_GRAY)));
        }

        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Terminal Integration:").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("• Insert into the Terminal's Mob Grinder module").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Recharge in Compression Machine with " + mobType.getDisplayName() + " Essence (" + ServerConfig.getMobCanisterRechargeEssenceCost() + "x for 100%)")
                .withStyle(ChatFormatting.GRAY));
    }
}
