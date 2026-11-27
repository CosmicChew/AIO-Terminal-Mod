package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.storage.StoredItemStack;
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
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class ItemDiskDriveItem extends Item {
    private final DriveTier tier;

    public ItemDiskDriveItem(Properties properties, DriveTier tier) {
        super(properties);
        this.tier = tier;
    }

    public DriveTier getTier() {
        return tier;
    }

    public int getMaxStorageSlots() {
        return tier.getSlotCount();
    }

    public long getTotalBytes() {
        return tier.getTotalBytes();
    }

    public static UUID getOrCreateUUID(ItemStack driveStack) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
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

    public static UUID getUUID(ItemStack driveStack) {
        return getOrCreateUUID(driveStack);
    }

    @Override
    public void onCraftedBy(ItemStack stack, Player player) {
        super.onCraftedBy(stack, player);
        getOrCreateUUID(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.EquipmentSlot slot) {
        super.inventoryTick(stack, level, entity, slot);
        getOrCreateUUID(stack);
    }

    public static List<StoredItemStack> loadItems(HolderLookup.Provider registries, ItemStack driveStack) {
        List<StoredItemStack> items = new ArrayList<>();
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return items;
        }

        getOrCreateUUID(driveStack);
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        tag.getList("DriveItems").ifPresent(list -> {
            for (int i = 0; i < list.size(); i++) {
                list.getCompound(i).ifPresent(itemTag -> {
                    StoredItemStack stored = StoredItemStack.load(registries, itemTag);
                    if (stored != null) {
                        items.add(stored);
                    }
                });
            }
        });

        return items;
    }

    public static void saveItems(HolderLookup.Provider registries, ItemStack driveStack, List<StoredItemStack> items) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return;
        }

        getOrCreateUUID(driveStack);
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        ListTag list = new ListTag();
        for (StoredItemStack item : items) {
            if (!item.isEmpty()) {
                list.add(item.save(registries));
            }
        }

        tag.put("DriveItems", list);
        driveStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        String tierHeader = "Item Storage Drive - " + tier.getDisplayName() + " Tier (" + tier.getByteLabel() + ")";
        tooltipAdder.accept(Component.literal(tierHeader)
                .withStyle(tier.getFormatting()).withStyle(ChatFormatting.BOLD));

        UUID driveUuid = getOrCreateUUID(stack);
        if (driveUuid != null) {
            String shortId = driveUuid.toString().substring(0, 8).toUpperCase();
            tooltipAdder.accept(Component.literal("Drive ID: #" + shortId)
                    .withStyle(ChatFormatting.DARK_AQUA));
        }

        int maxSlots = tier.getSlotCount();
        long totalBytes = tier.getTotalBytes();

        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        AtomicLong totalItems = new AtomicLong(0);
        AtomicLong usedSlots = new AtomicLong(0);

        tag.getList("DriveItems").ifPresent(list -> {
            usedSlots.set(list.size());
            for (int i = 0; i < list.size(); i++) {
                list.getCompound(i).ifPresent(itemTag -> {
                    totalItems.addAndGet(itemTag.getLongOr("Count", 0L));
                });
            }
        });

        if (tier.isCreative()) {
            tooltipAdder.accept(Component.literal("Capacity: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Infinite Bytes | Unlimited Types").withStyle(ChatFormatting.LIGHT_PURPLE)));
            tooltipAdder.accept(Component.literal("Types Used: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(usedSlots.get() + " / ∞").withStyle(ChatFormatting.YELLOW)));
            tooltipAdder.accept(Component.literal("Total Items Stored: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatCount(totalItems.get())).withStyle(ChatFormatting.GREEN)));
        } else {
            long usedBytes = tier.calculateUsedBytes((int) usedSlots.get(), totalItems.get());
            int percent = (totalBytes > 0) ? (int) Math.min(100, (usedBytes * 100) / totalBytes) : 0;

            tooltipAdder.accept(Component.literal("Capacity: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatBytes(totalBytes) + " | " + maxSlots + " Types").withStyle(ChatFormatting.WHITE)));

            tooltipAdder.accept(Component.literal("Bytes Used: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatBytes(usedBytes) + " / " + formatBytes(totalBytes) + " (" + percent + "%)")
                            .withStyle(percent >= 90 ? ChatFormatting.RED : (percent >= 70 ? ChatFormatting.GOLD : ChatFormatting.AQUA))));

            tooltipAdder.accept(Component.literal("Types Used: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(usedSlots.get() + " / " + maxSlots).withStyle(ChatFormatting.YELLOW)));

            tooltipAdder.accept(Component.literal("Total Items Stored: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatCount(totalItems.get())).withStyle(ChatFormatting.GREEN)));
        }

        tooltipAdder.accept(Component.literal("• 8 Items per Byte").withStyle(ChatFormatting.DARK_GRAY));
        tooltipAdder.accept(Component.literal("• Strict NBT / Component differentiation").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1_024) return bytes + " B";
        if (bytes < 1_048_576) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.2f MB", bytes / 1048576.0);
    }

    private static String formatCount(long count) {
        if (count < 1_000) return String.valueOf(count);
        if (count < 1_000_000) return String.format("%.1fK", count / 1_000.0);
        if (count < 1_000_000_000) return String.format("%.1fM", count / 1_000_000.0);
        return String.format("%.2fB", count / 1_000_000_000.0);
    }
}
