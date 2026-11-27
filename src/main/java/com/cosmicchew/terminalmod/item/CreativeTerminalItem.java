package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class CreativeTerminalItem extends TerminalItem {
    public CreativeTerminalItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return false;
    }

    @Override
    public void openTerminal(Player player, ItemStack stack) {
        ensureCreativeDrives(stack, player.level().registryAccess());
        super.openTerminal(player, stack);
    }

    public static void ensureCreativeDrives(ItemStack terminalStack, HolderLookup.Provider registries) {
        if (terminalStack.isEmpty()) return;
        CustomData customData = terminalStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        ListTag list = tag.getList("Drives").orElse(new ListTag());
        boolean hasItemDrive = false;
        boolean hasFluidDrive = false;

        for (int i = 0; i < list.size(); i++) {
            CompoundTag driveTag = list.getCompound(i).orElse(new CompoundTag());
            int bay = driveTag.getIntOr("Bay", -1);
            if (bay == 0) hasItemDrive = true;
            if (bay == 1) hasFluidDrive = true;
        }

        boolean modified = false;
        if (!hasItemDrive) {
            CompoundTag bay0 = new CompoundTag();
            bay0.putInt("Bay", 0);
            saveItem(bay0, "Item", new ItemStack(ModItems.CREATIVE_ITEM_DRIVE.get()), registries);
            list.add(bay0);
            modified = true;
        }
        if (!hasFluidDrive) {
            CompoundTag bay1 = new CompoundTag();
            bay1.putInt("Bay", 1);
            saveItem(bay1, "Item", new ItemStack(ModItems.CREATIVE_FLUID_DRIVE.get()), registries);
            list.add(bay1);
            modified = true;
        }

        if (modified) {
            tag.put("Drives", list);
            terminalStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        tooltipAdder.accept(Component.literal("Creative Storage Terminal").withStyle(ChatFormatting.LIGHT_PURPLE).withStyle(ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("Stored Power: ∞ / ∞ FE").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Pre-equipped with Creative Storage Drives").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Unlimited Slot View (Cloned Netherite Tier)").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("• Integrated 3x3 Crafting Grid").withStyle(ChatFormatting.GREEN));
        tooltipAdder.accept(Component.literal("• Creative Mode / JEI Exclusive (No Recipe)").withStyle(ChatFormatting.DARK_PURPLE));
        tooltipAdder.accept(Component.literal("• Configurable Quick-Access Hotkey (Default: [K])").withStyle(ChatFormatting.DARK_GREEN));
    }
}
