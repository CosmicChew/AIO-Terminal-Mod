package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.storage.StoredFluidStack;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class FluidDiskDriveItem extends Item {
    private final DriveTier tier;

    public FluidDiskDriveItem(Properties properties, DriveTier tier) {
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
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof FluidDiskDriveItem)) {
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

    public static List<StoredFluidStack> loadFluids(ItemStack driveStack) {
        List<StoredFluidStack> fluids = new ArrayList<>();
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof FluidDiskDriveItem)) {
            return fluids;
        }

        getOrCreateUUID(driveStack);
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        tag.getList("DriveFluids").ifPresent(list -> {
            for (int i = 0; i < list.size(); i++) {
                list.getCompound(i).ifPresent(itemTag -> {
                    StoredFluidStack stored = StoredFluidStack.load(itemTag);
                    if (stored != null) {
                        fluids.add(stored);
                    }
                });
            }
        });

        return fluids;
    }

    public static void saveFluids(ItemStack driveStack, List<StoredFluidStack> fluids) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof FluidDiskDriveItem)) {
            return;
        }

        getOrCreateUUID(driveStack);
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        ListTag list = new ListTag();
        for (StoredFluidStack fluid : fluids) {
            if (!fluid.isEmpty()) {
                list.add(fluid.save());
            }
        }

        tag.put("DriveFluids", list);
        driveStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static final long CREATIVE_STOCK_AMOUNT_MB = 10_000L;
    private static final int CREATIVE_STOCK_VERSION = 2;
    private static volatile List<Fluid> cachedCreativeFluids;

    /**
     * Lazily resolves and caches Water, Lava, Milk, and all registered {@code aioterminalmod} source fluids.
     */
    public static List<Fluid> getCreativeStockFluids() {
        List<Fluid> cached = cachedCreativeFluids;
        if (cached != null) return cached;
        List<Fluid> resolved = new ArrayList<>();
        java.util.Set<Fluid> seen = new java.util.HashSet<>();

        for (Fluid core : new Fluid[]{Fluids.WATER, Fluids.LAVA, NeoForgeMod.MILK.get()}) {
            if (core != null && core != Fluids.EMPTY && seen.add(core)) {
                resolved.add(core);
            }
        }
        for (var entry : BuiltInRegistries.FLUID.entrySet()) {
            Identifier id = entry.getKey().identifier();
            if (!TerminalMod.MODID.equals(id.getNamespace())) continue;
            Fluid fluid = entry.getValue();
            if (fluid == null || fluid == Fluids.EMPTY) continue;
            if (!fluid.isSource(fluid.defaultFluidState())) continue;
            if (seen.add(fluid)) {
                resolved.add(fluid);
            }
        }
        List<Fluid> immutable = List.copyOf(resolved);
        cachedCreativeFluids = immutable;
        return immutable;
    }

    /**
     * Builds a Creative Fluid Storage Drive pre-stocked with 10,000 mB (10K) each of Water, Lava,
     * Milk, and every registered {@code aioterminalmod} source fluid.
     */
    public static ItemStack createStockedCreativeFluidDriveStack() {
        ItemStack stack = new ItemStack(ModItems.CREATIVE_FLUID_DRIVE.get());
        ensureStockedCreativeFluidDrive(stack);
        return stack;
    }

    /**
     * Populates a Creative Fluid Storage Drive with 10,000 mB (10K) of core and mod source fluids
     * if unstocked or outdated.
     */
    public static void ensureStockedCreativeFluidDrive(ItemStack driveStack) {
        ensureStockedCreativeFluidDrive(driveStack, false);
    }

    /**
     * Ensures a Creative Fluid Storage Drive has at least 10,000 mB (10K) of core and all
     * {@code aioterminalmod} source fluids, optionally replenishing drained fluids.
     */
    public static void ensureStockedCreativeFluidDrive(ItemStack driveStack, boolean replenishExisting) {
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof FluidDiskDriveItem drive) || !drive.getTier().isCreative()) {
            return;
        }
        CustomData customData = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag existingTag = customData.copyTag();
        int stockVersion = existingTag.getIntOr("CreativeStockVersion", 0);
        boolean hasFluids = existingTag.contains("DriveFluids")
                && !existingTag.getList("DriveFluids").orElse(new ListTag()).isEmpty();
        if (hasFluids && stockVersion >= CREATIVE_STOCK_VERSION && !replenishExisting) {
            return;
        }

        java.util.Map<Fluid, StoredFluidStack> byFluid = new java.util.LinkedHashMap<>();
        List<StoredFluidStack> extraFluids = new ArrayList<>();
        java.util.Set<Fluid> stockFluidSet = new java.util.HashSet<>(getCreativeStockFluids());
        if (hasFluids) {
            for (StoredFluidStack f : loadFluids(driveStack)) {
                if (f.isEmpty()) continue;
                if (stockFluidSet.contains(f.getFluid()) && f.getComponents().isEmpty()) {
                    byFluid.merge(f.getFluid(), f, (a, b) -> a.getAmount() >= b.getAmount() ? a : b);
                } else {
                    extraFluids.add(f);
                }
            }
        }

        List<StoredFluidStack> stocked = new ArrayList<>();
        int slotIdx = 0;
        for (Fluid fluid : getCreativeStockFluids()) {
            StoredFluidStack existing = byFluid.get(fluid);
            long amount = existing != null ? Math.max(existing.getAmount(), CREATIVE_STOCK_AMOUNT_MB) : CREATIVE_STOCK_AMOUNT_MB;
            stocked.add(new StoredFluidStack(slotIdx++, fluid, amount));
        }
        for (StoredFluidStack extra : extraFluids) {
            stocked.add(new StoredFluidStack(slotIdx++, extra.getFluid(), extra.getAmount(), extra.getComponents()));
        }

        saveFluids(driveStack, stocked);
        CustomData updated = driveStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag updatedTag = updated.copyTag();
        updatedTag.putInt("CreativeStockVersion", CREATIVE_STOCK_VERSION);
        driveStack.set(DataComponents.CUSTOM_DATA, CustomData.of(updatedTag));
    }

    public static boolean canAcceptFluid(ItemStack driveStack, net.neoforged.neoforge.fluids.FluidStack incoming) {
        if (incoming == null || incoming.isEmpty()) return true;
        if (!StoredFluidStack.isStorable(incoming)) return false;
        if (driveStack.isEmpty() || !(driveStack.getItem() instanceof FluidDiskDriveItem driveItem)) return false;
        List<StoredFluidStack> stored = loadFluids(driveStack);
        for (StoredFluidStack s : stored) {
            if (s.matches(incoming)) return true;
        }
        return stored.size() < driveItem.getMaxStorageSlots();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        String tierHeader = "Fluid Storage Drive - " + tier.getDisplayName() + " Tier (" + tier.getByteLabel() + ")";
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

        AtomicLong totalAmount = new AtomicLong(0);
        AtomicLong usedSlots = new AtomicLong(0);

        tag.getList("DriveFluids").ifPresent(list -> {
            usedSlots.set(list.size());
            for (int i = 0; i < list.size(); i++) {
                list.getCompound(i).ifPresent(itemTag -> {
                    totalAmount.addAndGet(itemTag.getLongOr("Amount", 0L));
                });
            }
        });

        if (tier.isCreative()) {
            tooltipAdder.accept(Component.literal("Capacity: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Infinite Bytes | Unlimited Fluid Types").withStyle(ChatFormatting.LIGHT_PURPLE)));
            tooltipAdder.accept(Component.literal("Types Used: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(usedSlots.get() + " / ∞").withStyle(ChatFormatting.YELLOW)));
            tooltipAdder.accept(Component.literal("Total Fluid Stored: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatBuckets(totalAmount.get())).withStyle(ChatFormatting.AQUA)));
            tooltipAdder.accept(Component.literal("• Pre-stocked with 10K mB of every AIO fluid")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            // 1 bucket (1000 mB) per byte
            long totalBuckets = totalBytes; // 1 byte = 1 bucket (1,000 mB) in standard digital fluid storage
            long usedBuckets = (totalAmount.get() + 999L) / 1000L;
            long usedBytes = tier.calculateUsedBytes((int) usedSlots.get(), totalAmount.get());
            int percent = (totalBytes > 0) ? (int) Math.min(100, (usedBytes * 100) / totalBytes) : 0;

            tooltipAdder.accept(Component.literal("Capacity: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatBytes(totalBytes) + " | " + maxSlots + " Fluid Types").withStyle(ChatFormatting.WHITE)));

            tooltipAdder.accept(Component.literal("Bytes Used: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatBytes(usedBytes) + " / " + formatBytes(totalBytes) + " (" + percent + "%)")
                            .withStyle(percent >= 90 ? ChatFormatting.RED : (percent >= 70 ? ChatFormatting.GOLD : ChatFormatting.AQUA))));

            tooltipAdder.accept(Component.literal("Types Used: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(usedSlots.get() + " / " + maxSlots).withStyle(ChatFormatting.YELLOW)));

            tooltipAdder.accept(Component.literal("Total Fluid Stored: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatBuckets(totalAmount.get())).withStyle(ChatFormatting.AQUA)));
        }

        tooltipAdder.accept(Component.literal("• 1 Bucket (1000 mB) per Byte").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1_024) return bytes + " B";
        if (bytes < 1_048_576) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.2f MB", bytes / 1048576.0);
    }

    private static String formatBuckets(long amountMb) {
        long buckets = amountMb / 1000L;
        long remMb = amountMb % 1000L;
        if (remMb == 0) {
            return formatCount(buckets) + " B";
        }
        return String.format("%.1f B (%d mB)", amountMb / 1000.0, amountMb);
    }

    private static String formatCount(long count) {
        if (count < 1_000) return String.valueOf(count);
        if (count < 1_000_000) return String.format("%.1fK", count / 1_000.0);
        if (count < 1_000_000_000) return String.format("%.1fM", count / 1_000_000.0);
        return String.format("%.2fB", count / 1_000_000_000.0);
    }
}

