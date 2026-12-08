package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog;
import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;

public class MobCanisterItem extends Item {
    @Nullable
    private final MobGrindType mobType;

    public MobCanisterItem(@Nullable MobGrindType mobType, Properties properties) {
        super(properties);
        this.mobType = mobType;
    }

    @Nullable
    public MobGrindType getMobType() {
        return mobType;
    }

    @Nullable
    public static Identifier getBoundEntityId(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Identifier bound = stack.get(ModDataComponents.BOUND_ENTITY_TYPE.get());
        if (bound != null) return bound;
        if (stack.getItem() instanceof MobCanisterItem mci && mci.mobType != null) {
            return BuiltInRegistries.ENTITY_TYPE.getKey(mci.mobType.getEntityType());
        }
        return null;
    }

    public static String resolveMobDisplayName(ItemStack stack) {
        if (stack.getItem() instanceof MobCanisterItem mci && mci.mobType != null) {
            return mci.mobType.getDisplayName();
        }
        Identifier id = getBoundEntityId(stack);
        if (id != null) {
            return BuiltInRegistries.ENTITY_TYPE.getOptional(id)
                    .map(t -> t.getDescription().getString())
                    .orElse(id.toString());
        }
        return "Unbound Mob";
    }

    public static String getTierLabel(ItemStack stack) {
        if (stack.getItem() instanceof MobCanisterItem mci && mci.mobType != null) {
            return mci.mobType.getTierLabel();
        }
        Identifier id = getBoundEntityId(stack);
        EntityType<?> type = id != null ? BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null) : null;
        return DynamicMobCatalog.getTierLabel(type);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (mobType != null) {
            return super.getName(stack);
        }
        if (getBoundEntityId(stack) != null) {
            return Component.literal("Sealed " + resolveMobDisplayName(stack) + " Canister");
        }
        return Component.literal("Sealed Mob Canister");
    }

    public int getMaxDurability() {
        return mobType != null
                ? Math.max(1, mobType.getMaxCanisterDurability())
                : Math.max(1, ServerConfig.getMobCanisterStandardDurability());
    }

    public static int getMaxDurability(ItemStack stack) {
        if (stack.getItem() instanceof MobCanisterItem canister) {
            if (canister.mobType != null) {
                return canister.getMaxDurability();
            }
            Identifier id = getBoundEntityId(stack);
            return Math.max(1, DynamicMobCatalog.getMaxCanisterDurability(id));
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

        String displayName = resolveMobDisplayName(stack);
        String tierLabel = getTierLabel(stack);

        if (depleted) {
            tooltipAdder.accept(Component.literal("DEPLETED - Recharge with " + displayName + " Essence")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            tooltipAdder.accept(Component.literal(String.format(Locale.US, "Durability: 0 / %,d (%s Tier)", max, tierLabel))
                    .withStyle(ChatFormatting.RED));
        } else {
            tooltipAdder.accept(Component.literal("Sealed " + displayName + " Canister")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            ChatFormatting durColor = ratio > 0.5F ? ChatFormatting.GREEN : (ratio > 0.2F ? ChatFormatting.YELLOW : ChatFormatting.RED);
            tooltipAdder.accept(Component.literal("Durability: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(String.format(Locale.US, "%,d / %,d", remaining, max)).withStyle(durColor))
                    .append(Component.literal(" (" + tierLabel + ")").withStyle(ChatFormatting.DARK_GRAY)));
        }

        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Terminal Integration:").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("• Insert into the Terminal's Mob Grinder module").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Recharge in Compression Machine with " + displayName + " Essence (" + ServerConfig.getMobCanisterRechargeEssenceCost() + "x for 100%)")
                .withStyle(ChatFormatting.GRAY));
    }
}
