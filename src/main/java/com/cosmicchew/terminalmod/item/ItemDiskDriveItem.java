package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.storage.StoredItemStack;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import org.jetbrains.annotations.Nullable;

public class ItemDiskDriveItem extends Item {
    public enum FilterMode {
        NONE,
        WHITELIST,
        BLACKLIST;

        public static FilterMode fromString(String str) {
            if (str != null) {
                for (FilterMode m : values()) {
                    if (m.name().equalsIgnoreCase(str)) return m;
                }
            }
            return NONE;
        }
    }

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

    public static final long CREATIVE_STOCK_AMOUNT = 10_000L;
    private static final int CREATIVE_STOCK_VERSION = 2;
    private static volatile List<Item> cachedNonCreativeModItems;

    /**
     * Returns true if the given item is a creative-only item, block, cell, or drive
     * that must be excluded from the Creative Item Storage Drive's auto-populated stock.
     */
    public static boolean isCreativeOnlyItem(Identifier id, Item item) {
        if (item == null || item == Items.AIR) return true;
        if (item instanceof CreativeTerminalBlockItem
                || item instanceof CreativeTerminalItem
                || item instanceof CreativeEnergyCellItem) {
            return true;
        }
        if (item instanceof ItemDiskDriveItem d && d.getTier().isCreative()) return true;
        if (item instanceof FluidDiskDriveItem d && d.getTier().isCreative()) return true;
        if (item instanceof PowerBankDriveItem d && d.getTier().isCreative()) return true;
        if (item instanceof FluidTankItem t
                && t.getBlock() instanceof com.cosmicchew.terminalmod.block.FluidTankBlock ft
                && ft.getTier().isCreative()) {
            return true;
        }
        if (item instanceof MekSuitUpgradeCardItem) {
            return false;
        }
        String path = id.getPath().toLowerCase(java.util.Locale.ROOT);
        return path.startsWith("creative_") || path.contains("creative");
    }

    /**
     * Lazily resolves and caches all non-creative {@code aioterminalmod} items.
     */
    public static List<Item> getNonCreativeModItems() {
        List<Item> cached = cachedNonCreativeModItems;
        if (cached != null) return cached;
        List<Item> resolved = new ArrayList<>();
        for (var entry : BuiltInRegistries.ITEM.entrySet()) {
            Identifier id = entry.getKey().identifier();
            if (!TerminalMod.MODID.equals(id.getNamespace())) continue;
            Item item = entry.getValue();
            if (isCreativeOnlyItem(id, item)) continue;
            resolved.add(item);
        }
        List<Item> immutable = List.copyOf(resolved);
        cachedNonCreativeModItems = immutable;
        return immutable;
    }

    /**
     * Builds a Creative Item Storage Drive pre-stocked with 10,000 (10K) of every non-creative
     * {@code aioterminalmod} item/block.
     */
    public static ItemStack createStockedCreativeDriveStack(HolderLookup.Provider registries) {
        ItemStack stack = new ItemStack(ModItems.CREATIVE_ITEM_DRIVE.get());
        ensureStockedCreativeDrive(registries, stack);
        return stack;
    }

    /**
     * Populates a Creative Item Storage Drive with 10,000 (10K) of every non-creative
     * {@code aioterminalmod} item/block if unstocked or outdated.
     */
    public static void ensureStockedCreativeDrive(HolderLookup.Provider registries, ItemStack driveStack) {
        ensureStockedCreativeDrive(registries, driveStack, false);
    }

    /**
     * Ensures a Creative Item Storage Drive has at least 10,000 (10K) of every non-creative
     * {@code aioterminalmod} item/block, optionally replenishing extracted items.
     */
    public static void ensureStockedCreativeDrive(HolderLookup.Provider registries, ItemStack driveStack, boolean replenishExisting) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem drive) || !drive.getTier().isCreative()) {
            return;
        }
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag existingTag = customData.copyTag();
        int stockVersion = existingTag.getIntOr("CreativeStockVersion", 0);
        boolean hasItems = existingTag.contains("DriveItems")
                && !existingTag.getList("DriveItems").orElse(new ListTag()).isEmpty();
        if (hasItems && stockVersion >= CREATIVE_STOCK_VERSION && !replenishExisting) {
            return;
        }

        java.util.Map<Item, StoredItemStack> byItem = new java.util.LinkedHashMap<>();
        List<StoredItemStack> extraEntries = new ArrayList<>();
        if (hasItems) {
            for (StoredItemStack s : loadItems(registries, driveStack)) {
                if (s.isEmpty()) continue;
                Item item = s.getPrototype().getItem();
                Identifier id = BuiltInRegistries.ITEM.getKey(item);
                if (TerminalMod.MODID.equals(id.getNamespace())) {
                    if (isCreativeOnlyItem(id, item)) continue;
                    if (!s.getPrototype().isComponentsPatchEmpty()) {
                        extraEntries.add(s);
                    } else {
                        byItem.merge(item, s, (a, b) -> {
                            a.setCount(Math.max(a.getCount(), b.getCount()));
                            return a;
                        });
                    }
                } else {
                    extraEntries.add(s);
                }
            }
        }

        List<StoredItemStack> stocked = new ArrayList<>();
        int slotIdx = 0;
        for (Item item : getNonCreativeModItems()) {
            StoredItemStack existing = byItem.get(item);
            long count = existing != null ? Math.max(existing.getCount(), CREATIVE_STOCK_AMOUNT) : CREATIVE_STOCK_AMOUNT;
            stocked.add(new StoredItemStack(slotIdx++, new ItemStack(item), count));
        }
        for (StoredItemStack extra : extraEntries) {
            stocked.add(new StoredItemStack(slotIdx++, extra.getPrototype(), extra.getCount()));
        }

        saveItems(registries, driveStack, stocked);
        CustomData updated = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag updatedTag = updated.copyTag();
        updatedTag.putInt("CreativeStockVersion", CREATIVE_STOCK_VERSION);
        driveStack.set(DataComponents.CUSTOM_DATA, CustomData.of(updatedTag));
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

    public static FilterMode getFilterMode(ItemStack driveStack) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return FilterMode.NONE;
        }
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return FilterMode.fromString(tag.getStringOr("FilterMode", "NONE"));
    }

    public static void setFilterMode(ItemStack driveStack, FilterMode mode) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return;
        }
        getOrCreateUUID(driveStack);
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putString("FilterMode", mode != null ? mode.name() : FilterMode.NONE.name());
        driveStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static List<String> getTagFilters(ItemStack driveStack) {
        List<String> tags = new ArrayList<>();
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return tags;
        }
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.getList("TagFilters").ifPresent(list -> {
            for (int i = 0; i < list.size(); i++) {
                list.getString(i).ifPresent(tags::add);
            }
        });
        return tags;
    }

    public static void setTagFilters(ItemStack driveStack, List<String> tags) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return;
        }
        getOrCreateUUID(driveStack);
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        ListTag list = new ListTag();
        if (tags != null) {
            for (String t : tags) {
                if (t != null && !t.isBlank()) {
                    list.add(StringTag.valueOf(t.trim()));
                }
            }
        }
        tag.put("TagFilters", list);
        driveStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static List<String> getModFilters(ItemStack driveStack) {
        List<String> mods = new ArrayList<>();
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return mods;
        }
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.getList("ModFilters").ifPresent(list -> {
            for (int i = 0; i < list.size(); i++) {
                list.getString(i).ifPresent(mods::add);
            }
        });
        return mods;
    }

    public static void setModFilters(ItemStack driveStack, List<String> mods) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return;
        }
        getOrCreateUUID(driveStack);
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        ListTag list = new ListTag();
        if (mods != null) {
            for (String m : mods) {
                if (m != null && !m.isBlank()) {
                    list.add(StringTag.valueOf(m.trim()));
                }
            }
        }
        tag.put("ModFilters", list);
        driveStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static boolean isBlockUnstackableNbt(ItemStack driveStack) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return false;
        }
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.getBooleanOr("BlockUnstackableNbt", false);
    }

    public static void setBlockUnstackableNbt(ItemStack driveStack, boolean block) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) {
            return;
        }
        getOrCreateUUID(driveStack);
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putBoolean("BlockUnstackableNbt", block);
        driveStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static boolean isUnstackableOrNbtHeavy(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getMaxStackSize() == 1) return true;
        if (stack.isDamaged() || stack.isEnchanted()) return true;
        if (stack.has(DataComponents.CUSTOM_DATA)) return true;
        return false;
    }

    private static final Set<String> KNOWN_TAGS = Set.of(
            "c:ores", "c:ingots", "c:gems", "c:raw_materials", "c:tools", "c:armor",
            "c:foods", "c:food", "c:enchantables", "c:crops", "c:seeds", "c:dusts",
            "c:storage_blocks", "minecraft:logs", "minecraft:planks"
    );

    public static boolean isKnownItemTag(String tagStr) {
        if (tagStr == null) return false;
        String clean = tagStr.startsWith("#") ? tagStr.substring(1).trim() : tagStr.trim();
        return KNOWN_TAGS.contains(clean);
    }

    public static boolean isValidRule(String rule, @Nullable HolderLookup.Provider registries) {
        if (rule == null || rule.isBlank()) return false;
        String clean = rule.trim();
        if (clean.contains(" ")) return false;

        // Mod ID: must start with @ and match loaded mod ID
        if (clean.startsWith("@")) {
            String modId = clean.substring(1).trim().toLowerCase();
            if (modId.isEmpty() || modId.contains(" ")) return false;
            return net.neoforged.fml.ModList.get().isLoaded(modId);
        }

        // Item Tag: must start with #, be valid Identifier, and exist in item tag registry or known tags
        if (clean.startsWith("#")) {
            String tagStr = clean.substring(1).trim();
            if (tagStr.isEmpty() || tagStr.contains(" ")) return false;
            Identifier id = Identifier.tryParse(tagStr);
            if (id == null) return false;
            TagKey<Item> tagKey = TagKey.create(Registries.ITEM, id);
            if (registries != null) {
                var lookup = registries.lookup(Registries.ITEM);
                if (lookup.isPresent() && lookup.get().get(tagKey).isPresent()) return true;
            }
            if (BuiltInRegistries.ITEM.get(tagKey).isPresent()) return true;
            if (BuiltInRegistries.ITEM.getTagOrEmpty(tagKey).iterator().hasNext()) return true;
            return isKnownItemTag(tagStr);
        }

        // Item ID: must be valid Identifier, exist in BuiltInRegistries.ITEM, and not be minecraft:air
        Identifier id = Identifier.tryParse(clean);
        if (id == null) return false;
        if (id.getNamespace().equals("minecraft") && id.getPath().equals("air")) return false;
        if (registries != null) {
            var lookup = registries.lookup(Registries.ITEM);
            if (lookup.isPresent() && lookup.get().get(net.minecraft.resources.ResourceKey.create(Registries.ITEM, id)).isPresent()) {
                return true;
            }
        }
        return BuiltInRegistries.ITEM.containsKey(id);
    }

    public static boolean matchesTag(ItemStack stack, String tagStr) {
        if (stack.isEmpty() || tagStr == null || tagStr.isBlank()) return false;
        String clean = tagStr.trim();
        if (clean.startsWith("#")) {
            clean = clean.substring(1);
            Identifier id = Identifier.tryParse(clean);
            if (id == null) return false;
            TagKey<Item> tagKey = TagKey.create(Registries.ITEM, id);
            if (stack.is(tagKey)) return true;
            if (clean.equals("c:foods")) {
                TagKey<Item> alt = TagKey.create(Registries.ITEM, Identifier.tryParse("c:food"));
                if (stack.is(alt)) return true;
            } else if (clean.equals("c:food")) {
                TagKey<Item> alt = TagKey.create(Registries.ITEM, Identifier.tryParse("c:foods"));
                if (stack.is(alt)) return true;
            }
            return false;
        }
        Identifier id = Identifier.tryParse(clean);
        if (id == null) return false;
        TagKey<Item> tagKey = TagKey.create(Registries.ITEM, id);
        if (stack.is(tagKey)) return true;
        return BuiltInRegistries.ITEM.get(id).map(stack::is).orElse(false);
    }

    public static boolean matchesMod(ItemStack stack, String modStr) {
        if (stack.isEmpty() || modStr == null || modStr.isBlank()) return false;
        String clean = modStr.trim();
        if (clean.startsWith("@")) clean = clean.substring(1);
        Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return itemId != null && itemId.getNamespace().equalsIgnoreCase(clean);
    }

    public static final TagKey<Item> STORAGE_BLACKLIST = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath("aioterminalmod", "storage_blacklist"));

    public static boolean canAcceptItem(ItemStack driveStack, ItemStack incoming) {
        if (incoming.isEmpty()) return true;
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof ItemDiskDriveItem)) return false;

        // Modpack-configurable global blacklist (#aioterminalmod:storage_blacklist)
        if (incoming.is(STORAGE_BLACKLIST)) return false;
        // Prevent AIO drives being stored inside the same drive (recursion exploit)
        if (incoming.getItem() == driveStack.getItem() && getOrCreateUUID(incoming) != null
                && java.util.Objects.equals(getOrCreateUUID(incoming), getOrCreateUUID(driveStack))) return false;

        if (isBlockUnstackableNbt(driveStack) && isUnstackableOrNbtHeavy(incoming)) {
            return false;
        }

        FilterMode mode = getFilterMode(driveStack);
        if (mode == FilterMode.NONE) {
            return true;
        }

        List<String> tags = getTagFilters(driveStack);
        List<String> mods = getModFilters(driveStack);

        if (mode == FilterMode.WHITELIST) {
            if (tags.isEmpty() && mods.isEmpty()) {
                return false;
            }
            for (String tag : tags) {
                if (matchesTag(incoming, tag)) return true;
            }
            for (String mod : mods) {
                if (matchesMod(incoming, mod)) return true;
            }
            return false;
        } else if (mode == FilterMode.BLACKLIST) {
            for (String tag : tags) {
                if (matchesTag(incoming, tag)) return false;
            }
            for (String mod : mods) {
                if (matchesMod(incoming, mod)) return false;
            }
            return true;
        }
        return true;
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
            tooltipAdder.accept(Component.literal("• Pre-stocked with 10K of every non-creative AIO item")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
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

        FilterMode mode = getFilterMode(stack);
        List<String> tags = getTagFilters(stack);
        List<String> mods = getModFilters(stack);
        boolean blockNbt = isBlockUnstackableNbt(stack);
        int ruleCount = tags.size() + mods.size();

        if (mode == FilterMode.WHITELIST) {
            tooltipAdder.accept(Component.literal("Partitioned: WHITELIST (" + ruleCount + " rules)")
                    .withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
        } else if (mode == FilterMode.BLACKLIST) {
            tooltipAdder.accept(Component.literal("Tag Block: BLACKLIST (" + ruleCount + " rules)")
                    .withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
        }

        if (blockNbt) {
            tooltipAdder.accept(Component.literal("• Blocking Unstackable / NBT-Heavy")
                    .withStyle(ChatFormatting.YELLOW));
        }

        if (mode != FilterMode.NONE && ruleCount > 0) {
            for (String t : tags) {
                tooltipAdder.accept(Component.literal("  #" + (t.startsWith("#") ? t.substring(1) : t))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            for (String mod : mods) {
                tooltipAdder.accept(Component.literal("  @" + (mod.startsWith("@") ? mod.substring(1) : mod))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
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

