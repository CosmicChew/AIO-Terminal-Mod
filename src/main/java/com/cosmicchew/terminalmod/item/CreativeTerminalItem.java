package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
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
    public boolean openTerminal(Player player, ItemStack stack) {
        ensureCreativeDefaults(stack, player.level().registryAccess());
        return super.openTerminal(player, stack);
    }

    public static ItemStack createMaxedCreativeHandheldStack(HolderLookup.Provider registries) {
        ItemStack stack = new ItemStack(ModItems.CREATIVE_HANDHELD_TERMINAL.get());
        ensureCreativeDefaults(stack, registries);
        return stack;
    }

    public static void ensureCreativeDrives(ItemStack terminalStack, HolderLookup.Provider registries) {
        ensureCreativeDefaults(terminalStack, registries);
    }

    public static void ensureCreativeDefaults(ItemStack terminalStack, HolderLookup.Provider registries) {
        if (terminalStack.isEmpty()) return;
        CustomData customData = terminalStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        boolean modified = false;

        // 1. Storage Drives
        ListTag driveList = tag.getList("Drives").orElse(new ListTag());
        boolean hasItemDrive = false;
        boolean hasFluidDrive = false;

        for (int i = 0; i < driveList.size(); i++) {
            CompoundTag driveTag = driveList.getCompound(i).orElse(new CompoundTag());
            int bay = driveTag.getIntOr("Bay", -1);
            if (bay == 0) hasItemDrive = true;
            if (bay == 1) hasFluidDrive = true;
        }

        if (!hasItemDrive) {
            CompoundTag bay0 = new CompoundTag();
            bay0.putInt("Bay", 0);
            saveItem(bay0, "Item", ItemDiskDriveItem.createStockedCreativeDriveStack(registries), registries);
            driveList.add(bay0);
            modified = true;
        }
        if (!hasFluidDrive) {
            CompoundTag bay1 = new CompoundTag();
            bay1.putInt("Bay", 1);
            saveItem(bay1, "Item", FluidDiskDriveItem.createStockedCreativeFluidDriveStack(), registries);
            driveList.add(bay1);
            modified = true;
        }
        if (modified) {
            tag.put("Drives", driveList);
        }

        // 2. Upgrades (12 sockets)
        Item[] upgradeCards = new Item[] {
                ModItems.SMELTER_UPGRADE_CARD.get(),
                ModItems.BREWING_UPGRADE_CARD.get(),
                ModItems.ANVIL_UPGRADE_CARD.get(),
                ModItems.STONECUTTER_UPGRADE_CARD.get(),
                ModItems.ENCHANTING_UPGRADE_CARD.get(),
                ModItems.AUTOCRAFTING_UPGRADE_CARD.get(),
                ModItems.CARTOGRAPHY_UPGRADE_CARD.get(),
                ModItems.MAGNET_UPGRADE_CARD.get(),
                ModItems.BLOCK_MAGNET_UPGRADE_CARD.get(),
                ModItems.GRINDSTONE_UPGRADE_CARD.get(),
                ModItems.SMITHING_UPGRADE_CARD.get(),
                ModItems.WIRELESS_UPGRADE_CARD.get()
        };
        ListTag upgList = tag.getList("Upgrades").orElse(new ListTag());
        boolean[] hasSlot = new boolean[12];
        for (int i = 0; i < upgList.size(); i++) {
            CompoundTag ut = upgList.getCompound(i).orElse(new CompoundTag());
            int s = ut.getIntOr("Slot", -1);
            if (s >= 0 && s < 12) hasSlot[s] = true;
        }
        for (int i = 0; i < 12; i++) {
            if (!hasSlot[i]) {
                CompoundTag ut = new CompoundTag();
                ut.putInt("Slot", i);
                saveItem(ut, "Item", new ItemStack(upgradeCards[i]), registries);
                upgList.add(ut);
                modified = true;
            }
        }
        if (modified) {
            tag.put("Upgrades", upgList);
        }

        // 3. Modular Card
        if (!tag.contains("ModularCard")) {
            CompoundTag mcTag = new CompoundTag();
            saveItem(mcTag, "Card", new ItemStack(ModItems.MODULAR_CARD.get()), registries);
            tag.put("ModularCard", mcTag);
            modified = true;
        }

        // 4. Trading Hall Card
        if (!tag.contains("TradingHallCard")) {
            CompoundTag thTag = new CompoundTag();
            saveItem(thTag, "Card", new ItemStack(ModItems.TRADING_HALL_CARD.get()), registries);
            tag.put("TradingHallCard", thTag);
            modified = true;
        }

        // 5. Farm Chip (Modular Harvest Card)
        if (!tag.contains("FarmChip")) {
            CompoundTag fcTag = new CompoundTag();
            saveItem(fcTag, "Chip", new ItemStack(ModItems.MODULAR_HARVEST_CARD.get()), registries);
            tag.put("FarmChip", fcTag);
            modified = true;
        }

        // 6. Ranch Card (Modular Ranching Card)
        if (!tag.contains("RanchCard")) {
            CompoundTag rcTag = new CompoundTag();
            saveItem(rcTag, "Card", new ItemStack(ModItems.MODULAR_RANCHING_CARD.get()), registries);
            tag.put("RanchCard", rcTag);
            modified = true;
        }

        // 7. Wireless Card
        if (!tag.contains("WirelessCard")) {
            CompoundTag wcTag = new CompoundTag();
            saveItem(wcTag, "Item", new ItemStack(ModItems.WIRELESS_UPGRADE_CARD.get()), registries);
            tag.put("WirelessCard", wcTag);
            modified = true;
        }

        // 7.5. Mob Grind Module
        if (!tag.contains("MobGrindModule")) {
            CompoundTag mmTag = new CompoundTag();
            saveItem(mmTag, "Module", new ItemStack(ModItems.MOB_GRIND_MODULE.get()), registries);
            tag.put("MobGrindModule", mmTag);
            modified = true;
        }

        // 8. Agriculture Chips (all 30 chips)
        Item[] farmChips = new Item[] {
                ModItems.WHEAT_FARM_CHIP.get(),
                ModItems.CARROT_FARM_CHIP.get(),
                ModItems.POTATO_FARM_CHIP.get(),
                ModItems.PUMPKIN_FARM_CHIP.get(),
                ModItems.WATERMELON_FARM_CHIP.get(),
                ModItems.BEETROOT_FARM_CHIP.get(),
                ModItems.SUGAR_CANE_FARM_CHIP.get(),
                ModItems.CACTUS_FARM_CHIP.get(),
                ModItems.BAMBOO_FARM_CHIP.get(),
                ModItems.SWEET_BERRY_FARM_CHIP.get(),
                ModItems.COCOA_FARM_CHIP.get(),
                ModItems.KELP_FARM_CHIP.get(),
                ModItems.GLOW_BERRY_FARM_CHIP.get(),
                ModItems.TORCHFLOWER_FARM_CHIP.get(),
                ModItems.NETHER_WART_FARM_CHIP.get(),
                ModItems.RED_MUSHROOM_FARM_CHIP.get(),
                ModItems.BROWN_MUSHROOM_FARM_CHIP.get(),
                ModItems.CRIMSON_FUNGUS_FARM_CHIP.get(),
                ModItems.WARPED_FUNGUS_FARM_CHIP.get(),
                ModItems.OAK_FOREST_CHIP.get(),
                ModItems.BIRCH_FOREST_CHIP.get(),
                ModItems.SPRUCE_FOREST_CHIP.get(),
                ModItems.JUNGLE_FOREST_CHIP.get(),
                ModItems.ACACIA_FOREST_CHIP.get(),
                ModItems.DARK_OAK_FOREST_CHIP.get(),
                ModItems.CHERRY_FOREST_CHIP.get(),
                ModItems.MANGROVE_FOREST_CHIP.get(),
                ModItems.PALE_OAK_FOREST_CHIP.get(),
                ModItems.INDUSTRIAL_HEMP_FARM_CHIP.get(),
                ModItems.MULBERRY_FARM_CHIP.get()
        };
        ListTag agList = tag.getList("AgricultureChips").orElse(new ListTag());
        boolean[] hasAgSlot = new boolean[farmChips.length];
        for (int i = 0; i < agList.size(); i++) {
            CompoundTag at = agList.getCompound(i).orElse(new CompoundTag());
            int s = at.getIntOr("Slot", -1);
            if (s >= 0 && s < farmChips.length) hasAgSlot[s] = true;
        }
        for (int i = 0; i < farmChips.length; i++) {
            if (!hasAgSlot[i]) {
                CompoundTag at = new CompoundTag();
                at.putInt("Slot", i);
                saveItem(at, "Item", new ItemStack(farmChips[i]), registries);
                agList.add(at);
                modified = true;
            }
        }
        if (modified) {
            tag.put("AgricultureChips", agList);
        }

        if (modified) {
            terminalStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        tooltipAdder.accept(Component.translatable("item.aioterminalmod.creative_handheld_terminal").withStyle(ChatFormatting.LIGHT_PURPLE).withStyle(ChatFormatting.BOLD));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.creative_terminal.desc").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipAdder.accept(Component.literal("Stored Power: ∞ / ∞ FE").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Pre-equipped with Creative Storage Drives & All Modules").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Zero Power Cost for All Operations").withStyle(ChatFormatting.GREEN));
        tooltipAdder.accept(Component.literal("• Unlimited Slot View (Cloned Netherite Tier)").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("• Integrated 3x3 Crafting Grid").withStyle(ChatFormatting.GREEN));
        tooltipAdder.accept(Component.literal("• Creative Mode / JEI Exclusive (No Recipe)").withStyle(ChatFormatting.DARK_PURPLE));
        tooltipAdder.accept(Component.literal("• Configurable Quick-Access Hotkey (Default: [K])").withStyle(ChatFormatting.DARK_GREEN));
    }
}
