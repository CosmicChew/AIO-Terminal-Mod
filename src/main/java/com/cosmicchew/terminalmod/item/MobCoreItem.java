package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class MobCoreItem extends Item {
    @Nullable
    private final MobGrindType mobType;

    public MobCoreItem(@Nullable MobGrindType mobType, Properties properties) {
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
        if (stack.getItem() instanceof MobCoreItem mci && mci.mobType != null) {
            return BuiltInRegistries.ENTITY_TYPE.getKey(mci.mobType.getEntityType());
        }
        return null;
    }

    public static String resolveMobDisplayName(ItemStack stack) {
        if (stack.getItem() instanceof MobCoreItem mci && mci.mobType != null) {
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

    @Override
    public Component getName(ItemStack stack) {
        if (mobType != null) {
            return super.getName(stack);
        }
        if (getBoundEntityId(stack) != null) {
            return Component.literal(resolveMobDisplayName(stack) + " Core");
        }
        return Component.literal("Mob Core");
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        String displayName = resolveMobDisplayName(stack);
        tooltipAdder.accept(Component.literal("Synthesized " + displayName + " Core").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("• Highly condensed biological energy matrix").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Compress in the Compression Machine:").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("Requires 1x Core + 1x Empty Canister").withStyle(ChatFormatting.AQUA));
    }
}
