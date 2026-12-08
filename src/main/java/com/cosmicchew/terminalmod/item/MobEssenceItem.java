package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog;
import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class MobEssenceItem extends Item {
    @Nullable
    private final MobGrindType mobType;

    public MobEssenceItem(@Nullable MobGrindType mobType, Properties properties) {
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
        if (stack.getItem() instanceof MobEssenceItem mei && mei.mobType != null) {
            return BuiltInRegistries.ENTITY_TYPE.getKey(mei.mobType.getEntityType());
        }
        return null;
    }

    public static String resolveMobDisplayName(ItemStack stack) {
        if (stack.getItem() instanceof MobEssenceItem mei && mei.mobType != null) {
            return mei.mobType.getDisplayName();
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
            return Component.literal(resolveMobDisplayName(stack) + " Essence");
        }
        return Component.literal("Mob Essence");
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        String displayName = resolveMobDisplayName(stack);
        tooltipAdder.accept(Component.literal("Pure " + displayName + " Essence").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("• Concentrated life essence harvested from " + displayName).withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Refine in the Essence Chamber:").withStyle(ChatFormatting.YELLOW));
        Item dropItem;
        if (mobType != null) {
            dropItem = mobType.getSignatureDrop();
        } else {
            Identifier id = getBoundEntityId(stack);
            EntityType<?> entityType = id != null ? BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null) : null;
            dropItem = DynamicMobCatalog.getSignatureDrop(entityType);
        }
        Component dropName = dropItem != null ? new ItemStack(dropItem).getHoverName() : Component.literal("Drop");
        tooltipAdder.accept(Component.literal("Requires 64x Essence + 10x ")
                .append(dropName)
                .append(Component.literal(" + 15 XP Levels"))
                .withStyle(ChatFormatting.DARK_AQUA));
    }
}
