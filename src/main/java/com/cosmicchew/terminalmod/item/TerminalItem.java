package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.storage.StoredItemStack;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.cosmicchew.terminalmod.security.AccessRole;
import com.cosmicchew.terminalmod.security.SecurityMode;
import com.cosmicchew.terminalmod.security.AccessEntry;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public class TerminalItem extends Item {
    public static final int MAX_ENERGY = 50_000;
    public static final int MAX_CHARGE_RATE = 1_000;

    public TerminalItem(Properties properties) {
        super(properties);
    }

    public static int getEnergy(ItemStack stack) {
        if (stack.getItem() instanceof CreativeTerminalItem) {
            return getMaxEnergy(stack);
        }
        return stack.getOrDefault(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_ENERGY.get(), 0);
    }

    public static void setEnergy(ItemStack stack, int amount) {
        if (stack.getItem() instanceof CreativeTerminalItem) return;
        int clamped = Math.max(0, Math.min(getMaxEnergy(stack), amount));
        stack.set(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_ENERGY.get(), clamped);
    }

    public static int getMaxEnergy(ItemStack stack) {
        return com.cosmicchew.terminalmod.config.ServerConfig.getHandheldMaxEnergy();
    }

    public static boolean hasPower(ItemStack stack) {
        if (!com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower()) return true;
        if (stack.getItem() instanceof CreativeTerminalItem) return true;
        return getEnergy(stack) > 0;
    }

    public static void consumeEnergy(ItemStack stack, int amount) {
        if (!com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower() || stack.getItem() instanceof CreativeTerminalItem || amount <= 0) return;
        setEnergy(stack, getEnergy(stack) - amount);
    }

    public static int receiveEnergy(ItemStack stack, int amount, boolean simulate) {
        if (stack.getItem() instanceof CreativeTerminalItem || amount <= 0) return 0;
        int current = getEnergy(stack);
        int space = getMaxEnergy(stack) - current;
        int toReceive = Math.min(amount, space);
        if (!simulate && toReceive > 0) {
            setEnergy(stack, current + toReceive);
        }
        return toReceive;
    }

    public int getEnergyStored(ItemStack stack) {
        return getEnergy(stack);
    }

    public int getMaxEnergyStored(ItemStack stack) {
        return getMaxEnergy(stack);
    }

    public net.neoforged.neoforge.transfer.energy.EnergyHandler getEnergyHandler(net.neoforged.neoforge.transfer.access.ItemAccess itemAccess) {
        return new net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler(
                itemAccess,
                com.cosmicchew.terminalmod.init.ModDataComponents.STORED_ENERGY.get(),
                com.cosmicchew.terminalmod.config.ServerConfig.getHandheldMaxEnergy(),
                MAX_CHARGE_RATE,
                0
        );
    }

    public net.neoforged.neoforge.energy.IEnergyStorage getEnergyStorage(ItemStack stack) {
        return new net.neoforged.neoforge.energy.IEnergyStorage() {
            @Override
            public int receiveEnergy(int toReceive, boolean simulate) {
                return TerminalItem.receiveEnergy(stack, toReceive, simulate);
            }

            @Override
            public int extractEnergy(int toExtract, boolean simulate) {
                return 0; // Handheld terminal is an energy sink
            }

            @Override
            public int getEnergyStored() {
                return TerminalItem.getEnergy(stack);
            }

            @Override
            public int getMaxEnergyStored() {
                return TerminalItem.getMaxEnergy(stack);
            }

            @Override
            public boolean canExtract() {
                return false;
            }

            @Override
            public boolean canReceive() {
                return true;
            }
        };
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int energy = getEnergy(stack);
        int max = getMaxEnergy(stack);
        return max <= 0 ? 0 : Math.round(13.0F * (float) energy / (float) max);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int energy = getEnergy(stack);
        int max = getMaxEnergy(stack);
        float pct = max <= 0 ? 0.0f : (float) energy / (float) max;
        if (pct > 0.5f) return 0xFF00E5FF; // Electric cyan
        if (pct > 0.2f) return 0xFFFFD700; // Gold
        return 0xFFFF3333; // Red
    }

    @Override
    public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player != null && player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity terminalBe) {
            if (!level.isClientSide()) {
                com.cosmicchew.terminalmod.security.AccessRole role = terminalBe.getAccessRole(player);
                if (role == com.cosmicchew.terminalmod.security.AccessRole.NONE) {
                    player.sendOverlayMessage(Component.translatable("gui.aioterminalmod.security.link_denied").withStyle(ChatFormatting.RED));
                    return InteractionResult.FAIL;
                }

                ItemStack stack = context.getItemInHand();
                CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
                CompoundTag tag = customData.copyTag();

                boolean linkedCard = false;
                if (tag.contains("WirelessCard")) {
                    CompoundTag wTag = tag.getCompound("WirelessCard").orElse(new CompoundTag());
                    ItemStack card = loadItem(wTag, "Item", level.registryAccess());
                    if (!card.isEmpty() && card.getItem() instanceof WirelessCardItem) {
                        WirelessCardItem.link(card, pos, level.dimension());
                        CompoundTag newWTag = new CompoundTag();
                        saveItem(newWTag, "Item", card, level.registryAccess());
                        tag.put("WirelessCard", newWTag);
                        linkedCard = true;
                    }
                }

                tag.putLong("LinkedBlockPos", pos.asLong());
                tag.putString("LinkedDimension", level.dimension().identifier().toString());
                tag.putBoolean("WirelessLinked", true);
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

                String msg = linkedCard
                        ? "§aHandheld Terminal & installed Wireless Chip linked to Terminal at " + pos.toShortString() + " §7[" + level.dimension().identifier() + "]"
                        : "§aHandheld Terminal linked to Terminal at " + pos.toShortString() + " §7[" + level.dimension().identifier() + "]";
                player.sendOverlayMessage(Component.literal(msg));
            }
            return InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack heldItem = player.getItemInHand(hand);

        if (!level.isClientSide()) {
            if (!openTerminal(player, heldItem)) {
                return InteractionResult.CONSUME;
            }
        }

        return InteractionResult.SUCCESS;
    }

    public boolean openTerminal(Player player, ItemStack stack) {
        if (!player.level().isClientSide()) {
            CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            CompoundTag tag = customData.copyTag();
            BlockPos linkedPos = null;
            ResourceKey<Level> linkedDim = null;
            if (tag.contains("WirelessCard")) {
                CompoundTag wTag = tag.getCompound("WirelessCard").orElse(new CompoundTag());
                ItemStack card = loadItem(wTag, "Item", player.registryAccess());
                if (!card.isEmpty() && WirelessCardItem.isLinked(card)) {
                    linkedPos = WirelessCardItem.getLinkedPos(card);
                    linkedDim = WirelessCardItem.getLinkedDimension(card);
                }
            }
            if (linkedPos == null && tag.contains("LinkedBlockPos") && tag.contains("LinkedDimension")) {
                linkedPos = BlockPos.of(tag.getLongOr("LinkedBlockPos", 0L));
                String dimStr = tag.getStringOr("LinkedDimension", "");
                if (!dimStr.isEmpty()) {
                    linkedDim = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, Identifier.parse(dimStr));
                }
            }
            if (linkedPos != null && player.level().getServer() != null) {
                ServerLevel targetLevel = linkedDim != null ? player.level().getServer().getLevel(linkedDim) : (ServerLevel) player.level();
                if (targetLevel != null && targetLevel.isLoaded(linkedPos) && targetLevel.getBlockEntity(linkedPos) instanceof com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity be) {
                    com.cosmicchew.terminalmod.security.AccessRole role = be.getAccessRole(player);
                    if (role == com.cosmicchew.terminalmod.security.AccessRole.NONE) {
                        String ownerName = !be.getOwnerName().isEmpty() ? be.getOwnerName() : "another player";
                        player.sendOverlayMessage(Component.literal("Access Denied: This Terminal is locked by " + ownerName).withStyle(ChatFormatting.RED));
                        return false;
                    }
                }
            } else {
                com.cosmicchew.terminalmod.security.AccessRole role = getStandaloneAccessRole(stack, player);
                if (role == com.cosmicchew.terminalmod.security.AccessRole.NONE) {
                    String ownerName = getStandaloneOwnerName(stack);
                    if (ownerName.isEmpty()) ownerName = "another player";
                    player.sendOverlayMessage(Component.literal("Access Denied: This Handheld Terminal is locked by " + ownerName).withStyle(ChatFormatting.RED));
                    return false;
                }
            }
        }

        if (player instanceof net.neoforged.neoforge.common.extensions.IPlayerExtension neoforgePlayer) {
            CompoundTag syncTag = TerminalMenu.createFullSyncTag(player.level(), stack, player);
            neoforgePlayer.openMenu(
                    new SimpleMenuProvider(
                            (containerId, playerInventory, p) -> new TerminalMenu(containerId, playerInventory, stack),
                            Component.translatable("gui.aioterminalmod.terminal")
                    ),
                    buffer -> {
                        buffer.writeNbt(syncTag);
                    }
            );
            return true;
        }
        return false;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        super.inventoryTick(stack, level, entity, slot);
        if (entity instanceof ServerPlayer player) {
            if (hasPower(stack)) {
                tickMagnet(player, stack, level);
                if (player.containerMenu instanceof TerminalMenu menu && menu.isMenuOpen()) {
                    return;
                }
                tickBackgroundProcessing(stack, level);
            }
        }
    }

    public static void tickMagnet(Player player, ItemStack terminalStack, Level level) {
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel) || terminalStack.isEmpty()) return;
        CustomData customData = terminalStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        if (!hasUpgradeCard(tag, serverLevel.registryAccess(), UpgradeType.MAGNET)) return;

        // Handheld Magnet Modes:
        // 0 = Vaccum to Terminal Storage: [Enabled]
        // 1 = Vaccum to Player Inventory: [Enabled]
        // 2 = Vaccum: [Disabled]
        int magnetMode = tag.contains("HandheldMagnetMode") ? tag.getIntOr("HandheldMagnetMode", 0) : (tag.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1);
        if (magnetMode == 2) return; // Disabled

        double radius = com.cosmicchew.terminalmod.config.ServerConfig.getMagnetCardRadius();
        AABB searchBox = player.getBoundingBox().inflate(radius);
        List<ItemEntity> items = serverLevel.getEntitiesOfClass(ItemEntity.class, searchBox,
                item -> item.isAlive() && !item.hasPickUpDelay());

        boolean modified = false;
        for (ItemEntity itemEntity : items) {
            Vec3 playerPos = player.position().add(0, 0.75, 0);
            Vec3 itemPos = itemEntity.position();
            Vec3 delta = playerPos.subtract(itemPos);
            double dist = delta.length();

            if (dist > 0.1) {
                // Pull speed so items zoom towards player/terminal promptly
                Vec3 pull = delta.normalize().scale(Math.min(1.2, 0.5 + (radius - dist) * 0.1));
                itemEntity.setDeltaMovement(pull);
            }

            // Mode 0: Direct vacuum to Terminal Storage
            if (magnetMode == 0 && dist <= 3.0) {
                ItemStack groundStack = itemEntity.getItem();
                if (!groundStack.isEmpty()) {
                    if (player.containerMenu instanceof TerminalMenu menu && menu.isMenuOpen()) {
                        int before = groundStack.getCount();
                        menu.depositItemFromMagnet(groundStack);
                        if (groundStack.getCount() < before) {
                            modified = true;
                            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F,
                                    (player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.2F + 1.0F);
                        }
                    } else {
                        int before = groundStack.getCount();
                        if (depositToTerminalStack(terminalStack, groundStack, serverLevel.registryAccess())) {
                            modified = true;
                            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F,
                                    (player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.2F + 1.0F);
                        }
                    }

                    if (groundStack.isEmpty()) {
                        itemEntity.discard();
                        continue;
                    } else {
                        itemEntity.setItem(groundStack);
                    }
                }
            }

            // Mode 1: Vacuum directly to Player Inventory
            if (magnetMode == 1 && dist <= 2.5) {
                ItemStack groundStack = itemEntity.getItem();
                if (!groundStack.isEmpty()) {
                    if (player.getInventory().add(groundStack)) {
                        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F,
                                (player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.2F + 1.0F);
                    }

                    if (groundStack.isEmpty()) {
                        itemEntity.discard();
                    } else {
                        itemEntity.setItem(groundStack);
                    }
                }
            }
        }
    }

    public static boolean depositToTerminalStack(ItemStack terminalStack, ItemStack stack, HolderLookup.Provider registries) {
        if (terminalStack.isEmpty() || stack.isEmpty()) return false;
        CustomData customData = terminalStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        if (!tag.contains("Drives")) return false;
        var list = tag.getList("Drives").orElse(new ListTag());

        for (int i = 0; i < list.size(); i++) {
            CompoundTag driveTag = list.getCompound(i).orElse(new CompoundTag());
            int bay = driveTag.getIntOr("Bay", -1);
            if (bay < 0 || bay >= 2) continue;

            ItemStack driveStack = loadItem(driveTag, "Item", registries);
            if (!driveStack.isEmpty()) {
                if (driveStack.getItem() instanceof ItemDiskDriveItem itemDrive) {
                    List<StoredItemStack> storedItems = new ArrayList<>(ItemDiskDriveItem.loadItems(registries, driveStack));
                    boolean merged = false;
                    for (StoredItemStack entry : storedItems) {
                        if (ItemStack.isSameItemSameComponents(entry.getPrototype(), stack)) {
                            entry.setCount(entry.getCount() + stack.getCount());
                            stack.setCount(0);
                            merged = true;
                            break;
                        }
                    }

                    if (!merged && storedItems.size() < itemDrive.getMaxStorageSlots()) {
                        storedItems.add(new StoredItemStack(storedItems.size(), stack.copyWithCount(1), stack.getCount()));
                        stack.setCount(0);
                        merged = true;
                    }

                    if (merged) {
                        ItemDiskDriveItem.saveItems(registries, driveStack, storedItems);
                        saveItem(driveTag, "Item", driveStack, registries);
                        terminalStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static void tickBackgroundProcessing(ItemStack stack, ServerLevel level) {
        if (stack.isEmpty()) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        if (!tag.contains("Upgrades")) return;

        boolean hasSmelter = hasUpgradeCard(tag, level.registryAccess(), UpgradeType.SMELTER);
        boolean hasBrewing = hasUpgradeCard(tag, level.registryAccess(), UpgradeType.BREWING);
        if (!hasSmelter && !hasBrewing) return;

        boolean modified = false;

        // 1. Background Smelter Processing
        if (hasSmelter) {
            CompoundTag smelterTag = tag.getCompound("Smelter").orElse(new CompoundTag());
            ItemStack input = loadItem(smelterTag, "Input", level.registryAccess());
            ItemStack fuel = loadItem(smelterTag, "Fuel", level.registryAccess());
            ItemStack output = loadItem(smelterTag, "Output", level.registryAccess());
            int cookTime = smelterTag.getIntOr("CookTime", 0);
            int cookDuration = smelterTag.getIntOr("CookDuration", 200);
            int burnTime = smelterTag.getIntOr("BurnTime", 0);
            int maxBurnTime = smelterTag.getIntOr("MaxBurnTime", 0);

            if (burnTime > 0) {
                burnTime--;
                modified = true;
            }

            if (!input.isEmpty()) {
                SingleRecipeInput recipeInput = new SingleRecipeInput(input);
                var recipeOpt = level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING, recipeInput, level);
                if (recipeOpt.isPresent()) {
                    ItemStack res = recipeOpt.get().value().assemble(recipeInput);
                    boolean canOutput = output.isEmpty() || (ItemStack.isSameItemSameComponents(output, res) && output.getCount() + res.getCount() <= output.getMaxStackSize());
                    if (canOutput) {
                        if (burnTime <= 0 && !fuel.isEmpty() && level.fuelValues().isFuel(fuel)) {
                            burnTime = level.fuelValues().burnDuration(fuel);
                            maxBurnTime = burnTime;
                            fuel.shrink(1);
                            saveItem(smelterTag, "Fuel", fuel, level.registryAccess());
                            modified = true;
                        }

                        if (burnTime > 0) {
                            cookTime++;
                            if (cookTime >= cookDuration) {
                                cookTime = 0;
                                input.shrink(1);
                                saveItem(smelterTag, "Input", input, level.registryAccess());
                                if (output.isEmpty()) {
                                    output = res.copy();
                                } else {
                                    output.grow(res.getCount());
                                }
                                saveItem(smelterTag, "Output", output, level.registryAccess());
                            }
                            modified = true;
                        }
                    } else if (cookTime > 0) {
                        cookTime = Math.max(0, cookTime - 2);
                        modified = true;
                    }
                } else if (cookTime > 0) {
                    cookTime = Math.max(0, cookTime - 2);
                    modified = true;
                }
            } else if (cookTime > 0) {
                cookTime = Math.max(0, cookTime - 2);
                modified = true;
            }

            smelterTag.putInt("CookTime", cookTime);
            smelterTag.putInt("CookDuration", cookDuration);
            smelterTag.putInt("BurnTime", burnTime);
            smelterTag.putInt("MaxBurnTime", maxBurnTime);
            tag.put("Smelter", smelterTag);
        }

        // 2. Background Brewing Processing
        if (hasBrewing) {
            CompoundTag brewTag = tag.getCompound("Brewing").orElse(new CompoundTag());
            ItemStack fuelStack = loadItem(brewTag, "FuelStack", level.registryAccess());
            ItemStack ingredient = loadItem(brewTag, "Ingredient", level.registryAccess());
            ItemStack p0 = loadItem(brewTag, "Potion0", level.registryAccess());
            ItemStack p1 = loadItem(brewTag, "Potion1", level.registryAccess());
            ItemStack p2 = loadItem(brewTag, "Potion2", level.registryAccess());
            int brewTime = brewTag.getIntOr("BrewTime", 0);
            int brewFuel = brewTag.getIntOr("BrewFuel", 0);

            if (brewFuel <= 0 && fuelStack.is(Items.BLAZE_POWDER)) {
                fuelStack.shrink(1);
                saveItem(brewTag, "FuelStack", fuelStack, level.registryAccess());
                brewFuel = 20;
                modified = true;
            }

            if (brewFuel > 0 && !ingredient.isEmpty()) {
                var potionBrewing = level.potionBrewing();
                boolean canBrewAny = (!p0.isEmpty() && potionBrewing.hasMix(p0, ingredient))
                        || (!p1.isEmpty() && potionBrewing.hasMix(p1, ingredient))
                        || (!p2.isEmpty() && potionBrewing.hasMix(p2, ingredient));

                if (canBrewAny) {
                    brewTime++;
                    if (brewTime >= 400) {
                        brewTime = 0;
                        brewFuel--;
                        if (!p0.isEmpty() && potionBrewing.hasMix(p0, ingredient)) {
                            p0 = potionBrewing.mix(ingredient, p0);
                            saveItem(brewTag, "Potion0", p0, level.registryAccess());
                        }
                        if (!p1.isEmpty() && potionBrewing.hasMix(p1, ingredient)) {
                            p1 = potionBrewing.mix(ingredient, p1);
                            saveItem(brewTag, "Potion1", p1, level.registryAccess());
                        }
                        if (!p2.isEmpty() && potionBrewing.hasMix(p2, ingredient)) {
                            p2 = potionBrewing.mix(ingredient, p2);
                            saveItem(brewTag, "Potion2", p2, level.registryAccess());
                        }
                        ingredient.shrink(1);
                        saveItem(brewTag, "Ingredient", ingredient, level.registryAccess());
                    }
                    modified = true;
                } else if (brewTime > 0) {
                    brewTime = 0;
                    modified = true;
                }
            } else if (brewTime > 0) {
                brewTime = 0;
                modified = true;
            }

            brewTag.putInt("BrewTime", brewTime);
            brewTag.putInt("BrewFuel", brewFuel);
            tag.put("Brewing", brewTag);
        }

        if (modified) {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    public static boolean hasUpgradeCard(CompoundTag tag, HolderLookup.Provider registries, UpgradeType type) {
        if (!tag.contains("Upgrades")) return false;
        var list = tag.getList("Upgrades").orElse(new ListTag());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag upg = list.getCompound(i).orElse(new CompoundTag());
            ItemStack stack = loadItem(upg, "Item", registries);
            if (stack.getItem() instanceof UpgradeCardItem card && card.getUpgradeType() == type) {
                return true;
            }
        }
        return false;
    }

    public static ItemStack loadItem(CompoundTag parent, String key, HolderLookup.Provider registries) {
        if (parent == null) return ItemStack.EMPTY;
        Tag tag = parent.get(key);
        if (tag == null) return ItemStack.EMPTY;
        return ItemStack.CODEC.parse(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), tag)
                .resultOrPartial()
                .orElse(ItemStack.EMPTY);
    }

    public static void saveItem(CompoundTag parent, String key, ItemStack stack, HolderLookup.Provider registries) {
        if (!stack.isEmpty()) {
            ItemStack.CODEC.encodeStart(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), stack)
                    .resultOrPartial()
                    .ifPresent(itemTag -> parent.put(key, itemTag));
        } else {
            parent.remove(key);
        }
    }

    // ==================== Standalone Handheld Terminal Security ====================

    public static boolean hasStandaloneOwner(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        if (tag.contains("OwnerUUID")) {
            String uuidStr = tag.getStringOr("OwnerUUID", "");
            if (!uuidStr.isEmpty()) return true;
        }
        String name = tag.getStringOr("OwnerName", "");
        return !name.isEmpty() && !"Unclaimed".equalsIgnoreCase(name);
    }

    @Nullable
    public static UUID getStandaloneOwnerUuid(ItemStack stack) {
        if (stack.isEmpty()) return null;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        if (tag.contains("OwnerUUID")) {
            try {
                return UUID.fromString(tag.getStringOr("OwnerUUID", ""));
            } catch (Exception ignored) {}
        }
        return null;
    }

    public static String getStandaloneOwnerName(ItemStack stack) {
        if (stack.isEmpty()) return "";
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.getStringOr("OwnerName", "");
    }

    public static boolean claimStandaloneOwnership(ItemStack stack, ServerPlayer player) {
        if (stack.isEmpty() || player == null) return false;
        if (hasStandaloneOwner(stack)) return false;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putString("OwnerUUID", player.getUUID().toString());
        tag.putString("OwnerName", player.getName().getString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return true;
    }

    public static void setStandaloneOwner(ItemStack stack, @Nullable UUID ownerUuid, String ownerName) {
        if (stack.isEmpty()) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        if (ownerUuid != null) {
            tag.putString("OwnerUUID", ownerUuid.toString());
        } else {
            tag.remove("OwnerUUID");
        }
        tag.putString("OwnerName", ownerName != null ? ownerName : "");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static void transferStandaloneOwnership(ItemStack stack, UUID targetUuid, String targetName) {
        if (stack.isEmpty() || targetUuid == null) return;
        UUID oldOwnerUuid = getStandaloneOwnerUuid(stack);
        String oldOwnerName = getStandaloneOwnerName(stack);
        setStandaloneOwner(stack, targetUuid, targetName);
        if (oldOwnerUuid != null && !oldOwnerUuid.equals(targetUuid)) {
            addStandaloneWhitelistEntry(stack, new AccessEntry(oldOwnerUuid, (oldOwnerName != null && !oldOwnerName.isEmpty()) ? oldOwnerName : "Owner", AccessRole.FULL_ACCESS));
        }
    }

    public static SecurityMode getStandaloneSecurityMode(ItemStack stack) {
        if (stack.isEmpty()) return SecurityMode.PUBLIC;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return SecurityMode.byId(tag.getIntOr("SecurityMode", 0));
    }

    public static void setStandaloneSecurityMode(ItemStack stack, SecurityMode mode) {
        if (stack.isEmpty()) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putInt("SecurityMode", mode != null ? mode.ordinal() : 0);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static Map<UUID, AccessEntry> getStandaloneWhitelist(ItemStack stack) {
        Map<UUID, AccessEntry> map = new LinkedHashMap<>();
        if (stack.isEmpty()) return map;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.getList("Whitelist").ifPresent(list -> {
            for (int i = 0; i < list.size(); i++) {
                list.getCompound(i).ifPresent(et -> {
                    String uStr = et.getStringOr("UUID", "");
                    String name = et.getStringOr("Name", "");
                    int roleId = et.getIntOr("Role", AccessRole.FULL_ACCESS.getId());
                    if (!uStr.isEmpty()) {
                        try {
                            UUID u = UUID.fromString(uStr);
                            map.put(u, new AccessEntry(u, name, AccessRole.byId(roleId)));
                        } catch (Exception ignored) {}
                    }
                });
            }
        });
        return map;
    }

    public static void addStandaloneWhitelistEntry(ItemStack stack, AccessEntry entry) {
        if (stack.isEmpty() || entry == null || entry.playerUuid() == null) return;
        Map<UUID, AccessEntry> map = getStandaloneWhitelist(stack);
        map.put(entry.playerUuid(), entry);
        saveStandaloneWhitelist(stack, map);
    }

    public static void removeStandaloneWhitelistEntry(ItemStack stack, UUID playerUuid) {
        if (stack.isEmpty() || playerUuid == null) return;
        Map<UUID, AccessEntry> map = getStandaloneWhitelist(stack);
        map.remove(playerUuid);
        saveStandaloneWhitelist(stack, map);
    }

    public static void saveStandaloneWhitelist(ItemStack stack, Map<UUID, AccessEntry> map) {
        if (stack.isEmpty()) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        ListTag list = new ListTag();
        for (AccessEntry e : map.values()) {
            CompoundTag et = new CompoundTag();
            et.putString("UUID", e.playerUuid().toString());
            et.putString("Name", e.playerName());
            et.putInt("Role", e.role().getId());
            list.add(et);
        }
        tag.put("Whitelist", list);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Nullable
    public static UUID getStandaloneLockedTeamId(ItemStack stack) {
        if (stack.isEmpty()) return null;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        if (tag.contains("LockedTeamId")) {
            try {
                return UUID.fromString(tag.getStringOr("LockedTeamId", ""));
            } catch (Exception ignored) {}
        }
        return null;
    }

    public static String getStandaloneLockedTeamName(ItemStack stack) {
        if (stack.isEmpty()) return "";
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.getStringOr("LockedTeamName", "");
    }

    public static void setStandaloneLockedTeam(ItemStack stack, @Nullable UUID teamId, String teamName) {
        if (stack.isEmpty()) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        if (teamId != null) {
            tag.putString("LockedTeamId", teamId.toString());
        } else {
            tag.remove("LockedTeamId");
        }
        tag.putString("LockedTeamName", teamName != null ? teamName : "");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static AccessRole getStandaloneTeamMemberRole(ItemStack stack) {
        if (stack.isEmpty()) return AccessRole.FULL_ACCESS;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return AccessRole.byId(tag.getIntOr("TeamMemberRole", AccessRole.FULL_ACCESS.getId()));
    }

    public static void setStandaloneTeamMemberRole(ItemStack stack, AccessRole role) {
        if (stack.isEmpty()) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putInt("TeamMemberRole", role != null ? role.getId() : AccessRole.FULL_ACCESS.getId());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static AccessRole getStandaloneAllyRole(ItemStack stack) {
        if (stack.isEmpty()) return AccessRole.READ_ONLY;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return AccessRole.byId(tag.getIntOr("AllyRole", AccessRole.READ_ONLY.getId()));
    }

    public static void setStandaloneAllyRole(ItemStack stack, AccessRole role) {
        if (stack.isEmpty()) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putInt("AllyRole", role != null ? role.getId() : AccessRole.READ_ONLY.getId());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static boolean isStandaloneRespectFtbClaims(ItemStack stack) {
        if (stack.isEmpty()) return true;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.getBooleanOr("RespectFtbClaims", true);
    }

    public static void setStandaloneRespectFtbClaims(ItemStack stack, boolean respect) {
        if (stack.isEmpty()) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putBoolean("RespectFtbClaims", respect);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static AccessRole getStandaloneAccessRole(ItemStack stack, @Nullable Player player) {
        if (player == null || stack.isEmpty()) return AccessRole.NONE;
        UUID ownerUuid = getStandaloneOwnerUuid(stack);
        if (ownerUuid != null && ownerUuid.equals(player.getUUID())) {
            return AccessRole.OWNER;
        }
        if (NetworkSecurityHelper.isOp(player)) {
            return AccessRole.OWNER;
        }
        if (ownerUuid == null) {
            return AccessRole.OWNER; // Unclaimed handheld: full access until claimed
        }
        SecurityMode securityMode = getStandaloneSecurityMode(stack);
        if (securityMode == SecurityMode.PUBLIC) {
            return AccessRole.FULL_ACCESS;
        }
        if (securityMode == SecurityMode.PRIVATE) {
            return AccessRole.NONE;
        }
        if (securityMode == SecurityMode.WHITELIST) {
            AccessEntry entry = getStandaloneWhitelist(stack).get(player.getUUID());
            return entry != null ? entry.role() : AccessRole.NONE;
        }
        if (securityMode == SecurityMode.FTB_TEAM) {
            UUID lockedTeamId = getStandaloneLockedTeamId(stack);
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer && lockedTeamId != null) {
                if (FtbSecurityCompat.isTeamMember(lockedTeamId, serverPlayer)) {
                    return getStandaloneTeamMemberRole(stack);
                }
                if (FtbSecurityCompat.isTeamAlly(lockedTeamId, serverPlayer)) {
                    return getStandaloneAllyRole(stack);
                }
            }
            AccessEntry entry = getStandaloneWhitelist(stack).get(player.getUUID());
            return entry != null ? entry.role() : AccessRole.NONE;
        }
        return AccessRole.NONE;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        tooltipAdder.accept(Component.literal("AIO Handheld Terminal").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));

        int energy = getEnergy(stack);
        int max = getMaxEnergy(stack);
        tooltipAdder.accept(Component.literal("• Stored Power: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format(java.util.Locale.US, "%,d / %,d FE", energy, max))
                        .withStyle(energy > 0 ? ChatFormatting.AQUA : ChatFormatting.RED)));

        tooltipAdder.accept(Component.literal("• Dual Disk Drive Bays (Item & Fluid)").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Integrated 3x3 Crafting Grid").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("• Workstation Slot Memory & Background Smelting").withStyle(ChatFormatting.GREEN));
        tooltipAdder.accept(Component.literal("• Usable from Mainhand, Offhand, or Hotbar").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("• Configurable Quick-Access Hotkey (Default: [K])").withStyle(ChatFormatting.DARK_GREEN));

        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        BlockPos linkedPos = null;
        ResourceKey<Level> linkedDim = null;
        if (tag.contains("WirelessCard")) {
            CompoundTag wTag = tag.getCompound("WirelessCard").orElse(new CompoundTag());
            ItemStack card = loadItem(wTag, "Item", context.registries());
            if (!card.isEmpty() && WirelessCardItem.isLinked(card)) {
                linkedPos = WirelessCardItem.getLinkedPos(card);
                linkedDim = WirelessCardItem.getLinkedDimension(card);
            }
        }
        if (linkedPos == null && tag.contains("LinkedBlockPos") && tag.contains("LinkedDimension")) {
            linkedPos = BlockPos.of(tag.getLongOr("LinkedBlockPos", 0L));
            String dimStr = tag.getStringOr("LinkedDimension", "");
            if (!dimStr.isEmpty()) {
                linkedDim = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, Identifier.parse(dimStr));
            }
        }

        if (hasStandaloneOwner(stack)) {
            String ownerName = getStandaloneOwnerName(stack);
            SecurityMode mode = getStandaloneSecurityMode(stack);
            tooltipAdder.accept(Component.literal("• Owner: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(ownerName).withStyle(ChatFormatting.YELLOW)));
            tooltipAdder.accept(Component.literal("• Security: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(mode.getFormattedComponent()));
        }

        if (linkedPos != null) {
            tooltipAdder.accept(Component.literal("• Wireless Link: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(String.format("Linked to %s [%s]", linkedPos.toShortString(), linkedDim != null ? linkedDim.identifier().toString() : "world"))
                            .withStyle(ChatFormatting.GREEN)));
            tooltipAdder.accept(Component.literal("• Wireless FE Charging: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Active (Inventory & Curios slot)").withStyle(ChatFormatting.AQUA)));
        }
    }
}
