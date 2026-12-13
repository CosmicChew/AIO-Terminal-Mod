package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.compat.CuriosCompat;
import com.cosmicchew.terminalmod.compat.ae2.AE2Compat;
import com.cosmicchew.terminalmod.compat.mekanism.MekanismCompat;
import com.cosmicchew.terminalmod.config.CommonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Event hooks for the AIO Mek Suit:
 * - Zero durability loss (suit never breaks)
 * - Energy-based damage shielding (FE absorbed in place of health/durability)
 * - Independent Solar & Nuclear chestplate charging modules
 * - Configurable greater-than-Netherite breaking power & speed multiplier
 * - Per-armor-piece modular upgrade card abilities (Helmet, Chestplate, Leggings, Boots)
 */
public final class MekSuitEventHandler {
    private static final int FE_PER_HP_ABSORBED = 500;
    private static final int AUTO_FEED_FE_COST = 100;
    private static final int PASSIVE_ENERGY_BATCH_TICKS = 10;

    /** Tracks each player's last-seen armor Item instances so component-only updates never spam equip SFX. */
    private static final Map<UUID, Item[]> LAST_EQUIPPED_ARMOR = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_REAL_ARMOR_CHANGE_TICK = new ConcurrentHashMap<>();

    private static final TagKey<Item> C_POTIONS_TAG =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "potions"));

    private static final Identifier MOD_KNOCKBACK_RESIST =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_suit_knockback_resist");
    private static final Identifier MOD_EXPLOSION_KNOCKBACK_RESIST =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_suit_explosion_knockback_resist");
    private static final Identifier MOD_CREATIVE_FLIGHT =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_suit_creative_flight");
    private static final Identifier MOD_SPEED_BOOST =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_suit_speed_boost");
    private static final Identifier MOD_SOUL_SPEED =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_suit_soul_speed");
    private static final Identifier MOD_WAYPOINT_STEALTH =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_suit_waypoint_stealth");
    private static final Identifier MOD_STEP_UP =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_suit_step_up");
    private static final Identifier MOD_LUCK =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_suit_luck");

    private MekSuitEventHandler() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener(MekSuitEventHandler::onArmorHurt);
        gameBus.addListener(MekSuitEventHandler::onLivingIncomingDamage);
        gameBus.addListener(MekSuitEventHandler::onLivingDamagePre);
        gameBus.addListener(MekSuitEventHandler::onPlayerTick);
        gameBus.addListener(MekSuitEventHandler::onHarvestCheck);
        gameBus.addListener(MekSuitEventHandler::onBreakSpeed);
        gameBus.addListener(MekSuitEventHandler::onBreakBlock);
        gameBus.addListener(MekSuitEventHandler::onLivingVisibility);
        gameBus.addListener(MekSuitEventHandler::onLivingChangeTarget);
        gameBus.addListener(MekSuitEventHandler::onLivingEquipmentChange);
        gameBus.addListener(MekSuitEventHandler::onPlayLevelSoundAtPosition);
        gameBus.addListener(MekSuitEventHandler::onPlayerLoggedOut);
        gameBus.addListener(MekSuitEventHandler::onServerStopping);
    }

    private static void onLivingEquipmentChange(LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        EquipmentSlot slot = event.getSlot();
        if (!slot.isArmor()) return;
        int idx = armorSlotIndex(slot);
        if (idx < 0) return;

        Item[] prev = LAST_EQUIPPED_ARMOR.computeIfAbsent(player.getUUID(), k -> new Item[4]);
        Item toItem = event.getTo().isEmpty() ? null : event.getTo().getItem();
        if (!ItemStack.isSameItem(event.getFrom(), event.getTo())) {
            LAST_REAL_ARMOR_CHANGE_TICK.put(player.getUUID(), player.level().getGameTime());
        }
        prev[idx] = toItem;
    }

    /**
     * Suppresses redundant server-side {@code ARMOR_EQUIP_NETHERITE} sounds emitted by
     * {@code LivingEntity#onEquipItem} when only an already-equipped AIO Mek Suit piece's
     * {@code DataComponents} (e.g. energy or module state) changed via slot sync.
     */
    private static void onPlayLevelSoundAtPosition(PlayLevelSoundEvent.AtPosition event) {
        if (event.getLevel().isClientSide()) return;
        if (!event.getSound().is(SoundEvents.ARMOR_EQUIP_NETHERITE)) return;
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;

        Vec3 pos = event.getPosition();
        long now = serverLevel.getGameTime();
        for (ServerPlayer player : serverLevel.players()) {
            if (player.position().distanceToSqr(pos) > 0.25) continue;

            boolean wearingMek = false;
            boolean itemTypeChanged = false;
            Item[] tracked = LAST_EQUIPPED_ARMOR.computeIfAbsent(player.getUUID(), k -> new Item[4]);
            for (int i = 0; i < AioMekArmorItem.ARMOR_SLOTS.length; i++) {
                ItemStack cur = player.getItemBySlot(AioMekArmorItem.ARMOR_SLOTS[i]);
                Item curItem = cur.isEmpty() ? null : cur.getItem();
                if (curItem instanceof AioMekArmorItem) {
                    wearingMek = true;
                }
                if (tracked[i] != curItem) {
                    tracked[i] = curItem;
                    itemTypeChanged = true;
                }
            }
            if (itemTypeChanged) {
                LAST_REAL_ARMOR_CHANGE_TICK.put(player.getUUID(), now);
                return;
            }
            if (wearingMek) {
                long lastRealChange = LAST_REAL_ARMOR_CHANGE_TICK.getOrDefault(player.getUUID(), Long.MIN_VALUE);
                if (now - lastRealChange > 1L) {
                    event.setCanceled(true);
                }
                return;
            }
        }
    }

    private static int armorSlotIndex(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 0;
            case CHEST -> 1;
            case LEGS -> 2;
            case FEET -> 3;
            default -> -1;
        };
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() != null) {
            UUID uuid = event.getEntity().getUUID();
            LAST_EQUIPPED_ARMOR.remove(uuid);
            LAST_REAL_ARMOR_CHANGE_TICK.remove(uuid);
            BodycamServerManager.onPlayerLoggedOut(uuid);
        }
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        LAST_EQUIPPED_ARMOR.clear();
        LAST_REAL_ARMOR_CHANGE_TICK.clear();
        BodycamServerManager.onServerStopping();
    }

    public static boolean isTrueInvisibilityActive(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!(chest.getItem() instanceof AioMekArmorItem)) return false;
        if (!AioMekArmorItem.getUpgradeData(chest).isEnabled(MekSuitUpgrade.INVISIBILITY)) return false;
        if (!AioMekArmorItem.getChargeModule(chest).supportsInventoryPowerSharing()) return false;
        int cost = CommonConfig.getMekSuitTrueInvisibilityFePerTick();
        return player.getAbilities().instabuild || AioMekArmorItem.getTotalSuitEnergy(player) >= cost;
    }

    private static void onLivingVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player player && isTrueInvisibilityActive(player)) {
            event.modifyVisibility(0.0);
        }
    }

    private static void onLivingChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof Player player && isTrueInvisibilityActive(player)) {
            event.setCanceled(true);
        }
    }

    private static boolean isFireResistActive(Player player) {
        return AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.CHEST, MekSuitUpgrade.FIRE_RESIST);
    }

    private static void onArmorHurt(ArmorHurtEvent event) {
        for (EquipmentSlot slot : AioMekArmorItem.ARMOR_SLOTS) {
            ItemStack armor = event.getArmorItemStack(slot);
            if (!armor.isEmpty() && armor.getItem() instanceof AioMekArmorItem) {
                event.setNewDamage(slot, 0.0F);
            }
        }
    }

    private static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (player.level().isClientSide()) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        // Fire Resist Card (Chestplate): completely neutralize fire & lava damage
        if (event.getSource().is(DamageTypeTags.IS_FIRE)) {
            if (isFireResistActive(player)) {
                player.clearFire();
                event.setCanceled(true);
                return;
            }
            // Also protect against surface lava heat while walking on top of lava with Liquid Walking (Boots)
            if (AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.FEET, MekSuitUpgrade.LIQUID_WALKING)
                    && !player.isShiftKeyDown()
                    && isStandingOnLava(player)) {
                player.clearFire();
                event.setCanceled(true);
            }
        }
    }

    private static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (player.level().isClientSide()) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        float damage = event.getNewDamage();
        if (damage <= 0.0F) return;

        // Fire Resist Card safeguard (Chestplate)
        if (event.getSource().is(DamageTypeTags.IS_FIRE) && isFireResistActive(player)) {
            player.clearFire();
            event.setNewDamage(0.0F);
            return;
        }

        // Fall damage negation when wearing powered Mek Boots
        if (event.getSource().is(DamageTypeTags.IS_FALL)) {
            ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
            if (boots.getItem() instanceof AioMekArmorItem) {
                int feCost = Math.max(FE_PER_HP_ABSORBED, Math.round(damage * FE_PER_HP_ABSORBED));
                if (AioMekArmorItem.getStoredEnergy(boots) >= feCost) {
                    AioMekArmorItem.consumeEnergy(boots, feCost);
                    event.setNewDamage(0.0F);
                    return;
                }
            }
        }

        // Count powered Mek Suit pieces (each piece absorbs up to 22% of incoming damage -> 88% full set)
        int poweredPieces = 0;
        for (EquipmentSlot slot : AioMekArmorItem.ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof AioMekArmorItem && AioMekArmorItem.getStoredEnergy(stack) >= FE_PER_HP_ABSORBED) {
                poweredPieces++;
            }
        }
        if (poweredPieces <= 0) return;

        float absorbFraction = Math.min(0.88F, poweredPieces * 0.22F);
        float desiredAbsorb = damage * absorbFraction;
        int desiredFe = Math.max(1, Math.round(desiredAbsorb * FE_PER_HP_ABSORBED));
        int drainedFe = AioMekArmorItem.consumeSuitEnergy(player, desiredFe);
        if (drainedFe > 0) {
            float actualAbsorb = Math.min(desiredAbsorb, (float) drainedFe / (float) FE_PER_HP_ABSORBED);
            event.setNewDamage(Math.max(0.0F, damage - actualAbsorb));
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();

        // Liquid Walking (Boots) runs on BOTH client and server for smooth, zero-rubberband surface walking
        if (AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.FEET, MekSuitUpgrade.LIQUID_WALKING)) {
            tickLiquidWalking(player);
        }

        if (!(player instanceof ServerPlayer serverPlayer)) return;
        Level level = serverPlayer.level();
        if (!(level instanceof ServerLevel serverLevel)) return;

        // Keep equipped armor Item snapshot warm for component-only equip-sound suppression
        Item[] tracked = LAST_EQUIPPED_ARMOR.computeIfAbsent(serverPlayer.getUUID(), k -> new Item[4]);
        for (int i = 0; i < AioMekArmorItem.ARMOR_SLOTS.length; i++) {
            ItemStack cur = serverPlayer.getItemBySlot(AioMekArmorItem.ARMOR_SLOTS[i]);
            Item curItem = cur.isEmpty() ? null : cur.getItem();
            if (tracked[i] != curItem) {
                tracked[i] = curItem;
                LAST_REAL_ARMOR_CHANGE_TICK.put(serverPlayer.getUUID(), serverLevel.getGameTime());
            }
        }

        // Skip passive energy component writes in Creative Mode (prevents CreativeInventoryListener
        // ClientboundContainerSetSlotPacket <-> ServerboundSetCreativeModeSlotPacket ping-pong
        // equip-sound spam and cursor-pickup duplication) or while carrying an item on the cursor.
        boolean allowPassiveEnergyMutation = !serverPlayer.getAbilities().instabuild
                && serverPlayer.containerMenu.getCarried().isEmpty();

        // 1. Modular Solar & Nuclear Charging across all 4 equipped AIO Mek Suit pieces (batched every 10 ticks)
        if (allowPassiveEnergyMutation && (serverPlayer.tickCount % PASSIVE_ENERGY_BATCH_TICKS == 0)) {
            int totalGenerated = 0;
            for (EquipmentSlot slot : AioMekArmorItem.ARMOR_SLOTS) {
                ItemStack armor = serverPlayer.getItemBySlot(slot);
                if (armor.isEmpty() || !(armor.getItem() instanceof AioMekArmorItem)) continue;

                SuitChargeModule module = AioMekArmorItem.getChargeModule(armor);
                if (module == SuitChargeModule.NUCLEAR) {
                    int gen = CommonConfig.getMekSuitNuclearFePerTick() * PASSIVE_ENERGY_BATCH_TICKS;
                    if (gen > 0) {
                        totalGenerated += gen;
                    }
                } else if (module == SuitChargeModule.SOLAR) {
                    if (serverLevel.dimensionType().hasSkyLight()
                            && serverLevel.isBrightOutside()
                            && serverLevel.canSeeSky(serverPlayer.blockPosition().above())) {
                        int peak = CommonConfig.getMekSuitSolarFePerTick();
                        int perTick = serverLevel.isThundering()
                                ? Math.max(1, (int) Math.round(peak * 0.15))
                                : (serverLevel.isRaining() ? Math.max(1, (int) Math.round(peak * 0.40)) : peak);
                        if (perTick > 0) {
                            totalGenerated += perTick * PASSIVE_ENERGY_BATCH_TICKS;
                        }
                    }
                }
            }
            if (totalGenerated > 0) {
                AioMekArmorItem.distributeSuitEnergy(serverPlayer, totalGenerated);
            }

            // 2. Passive Inventory Power Sharing (strictly gated to Solar tier or higher, batched every 10 ticks)
            tickInventoryPowerSharing(serverPlayer, PASSIVE_ENERGY_BATCH_TICKS);
        }

        // 3. Per-Armor-Piece Modular Upgrade Cards
        tickSuitUpgradesServer(serverPlayer);
    }

    /**
     * Passively charges rechargeable FE, AE2 (2 FE = 1 AE), and Mekanism Joules (1 FE = 2.5 J)
     * items in the player's main inventory, hotbar, offhand, and Curios slots.
     * Strictly gated to equipped AIO Mek Suit pieces with Solar tier or higher installed.
     */
    private static void tickInventoryPowerSharing(ServerPlayer player, int tickBatch) {
        if (player.getAbilities().instabuild || !player.containerMenu.getCarried().isEmpty()) return;
        int maxPerTick = CommonConfig.getMekSuitInventoryShareFePerTick();
        if (maxPerTick <= 0) return;
        long batchCap = (long) maxPerTick * Math.max(1, tickBatch);

        // Collect supplying suit pieces that meet the Solar-or-higher tier gate
        List<ItemStack> suppliers = new ArrayList<>(4);
        long totalSupplierFe = 0L;
        for (EquipmentSlot slot : AioMekArmorItem.ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (piece.getItem() instanceof AioMekArmorItem
                    && AioMekArmorItem.getChargeModule(piece).supportsInventoryPowerSharing()) {
                int stored = AioMekArmorItem.getStoredEnergy(piece);
                if (stored > 0) {
                    suppliers.add(piece);
                    totalSupplierFe += stored;
                }
            }
        }
        if (suppliers.isEmpty() || totalSupplierFe <= 0L) {
            return;
        }

        int remainingBudget = (int) Math.min(batchCap, totalSupplierFe);
        int totalTransferred = 0;
        boolean touchedInventory = false;

        // Scan main inventory & hotbar (0..35)
        Inventory inv = player.getInventory();
        for (int i = 0; i < 36 && remainingBudget > 0; i++) {
            ItemStack candidate = inv.getItem(i);
            if (isSkippedPowerShareTarget(candidate)) continue;
            int moved = chargeInventoryItem(candidate, remainingBudget);
            if (moved > 0) {
                remainingBudget -= moved;
                totalTransferred += moved;
                touchedInventory = true;
            }
        }

        // Scan offhand
        if (remainingBudget > 0) {
            ItemStack offhand = player.getOffhandItem();
            if (!isSkippedPowerShareTarget(offhand)) {
                int moved = chargeInventoryItem(offhand, remainingBudget);
                if (moved > 0) {
                    remainingBudget -= moved;
                    totalTransferred += moved;
                    touchedInventory = true;
                }
            }
        }

        // Scan Curios slots if Curios is loaded
        if (remainingBudget > 0 && ModList.get().isLoaded("curios")) {
            for (ItemStack curio : CuriosCompat.getAllCurios(player)) {
                if (remainingBudget <= 0) break;
                if (isSkippedPowerShareTarget(curio)) continue;
                int moved = chargeInventoryItem(curio, remainingBudget);
                if (moved > 0) {
                    remainingBudget -= moved;
                    totalTransferred += moved;
                }
            }
        }

        // Deduct exact transferred FE from the supplying Solar/Nuclear-tier suit piece(s)
        if (totalTransferred > 0) {
            int toDrain = totalTransferred;
            for (ItemStack supplier : suppliers) {
                if (toDrain <= 0) break;
                toDrain -= AioMekArmorItem.consumeEnergy(supplier, toDrain);
            }
            if (touchedInventory) {
                // Only marks the inventory dirty; standard container sync ships the new components.
                inv.setChanged();
            }
        }
    }

    private static boolean isSkippedPowerShareTarget(ItemStack stack) {
        return stack.isEmpty() || stack.getItem() instanceof AioMekArmorItem;
    }

    public static int chargeInventoryItem(ItemStack stack, int maxFe) {
        if (stack.isEmpty() || maxFe <= 0) return 0;

        // 1. Standard NeoForge 26.1.2 FE Item Capability (covers terminalmod, FTB, and modded FE items).
        //    Mutates the live stack in place; the slot is never replaced.
        int accepted = EnergyChargeHelper.chargeInPlace(stack, maxFe);
        if (accepted > 0) {
            return accepted;
        }

        // 2. Soft-dependency AE2 Power Storage Items (2 FE = 1 AE)
        if (AE2Compat.isLoaded()) {
            int consumed = AE2Compat.chargeAE2Item(stack, maxFe);
            if (consumed > 0) {
                return consumed;
            }
        }

        // 3. Soft-dependency Mekanism Joules Items (1 FE = 2.5 J)
        if (MekanismCompat.isLoaded()) {
            int consumed = MekanismCompat.chargeMekanismItem(stack, maxFe);
            if (consumed > 0) {
                return consumed;
            }
        }

        return 0;
    }

    private static void tickSuitUpgradesServer(ServerPlayer player) {
        // --- HELMET: Nightvision ---
        if (AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.HEAD, MekSuitUpgrade.NIGHTVISION)) {
            MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
            if (current == null || current.getDuration() < 240) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false, true));
            }
        } else {
            MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
            if (current != null && current.isAmbient() && current.getDuration() <= 320) {
                player.removeEffect(MobEffects.NIGHT_VISION);
            }
        }

        // --- HELMET: Waterbreathing ---
        if (AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.HEAD, MekSuitUpgrade.WATERBREATHING)) {
            if (player.getAirSupply() < player.getMaxAirSupply()) {
                player.setAirSupply(player.getMaxAirSupply());
            }
            if (player.isUnderWater() || player.isEyeInFluid(FluidTags.WATER)) {
                MobEffectInstance current = player.getEffect(MobEffects.WATER_BREATHING);
                if (current == null || current.getDuration() < 120) {
                    player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 220, 0, true, false, true));
                }
            }
        } else {
            MobEffectInstance current = player.getEffect(MobEffects.WATER_BREATHING);
            if (current != null && current.isAmbient() && current.getDuration() <= 220) {
                player.removeEffect(MobEffects.WATER_BREATHING);
            }
        }

        // --- HELMET: Auto-Feed ---
        if (AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.HEAD, MekSuitUpgrade.AUTO_FEED)
                && (player.tickCount % 10 == 0)) {
            tickAutoFeed(player);
        }

        // --- CHESTPLATE: Fire Resist ---
        if (isFireResistActive(player)) {
            if (player.isOnFire()) {
                player.clearFire();
            }
            MobEffectInstance current = player.getEffect(MobEffects.FIRE_RESISTANCE);
            if (current == null || current.getDuration() < 120) {
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 220, 0, true, false, true));
            }
        } else {
            MobEffectInstance current = player.getEffect(MobEffects.FIRE_RESISTANCE);
            if (current != null && current.isAmbient() && current.getDuration() <= 220) {
                player.removeEffect(MobEffects.FIRE_RESISTANCE);
            }
        }

        // --- CHESTPLATE: Strength (Strength II) ---
        if (AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.CHEST, MekSuitUpgrade.STRENGTH)) {
            MobEffectInstance current = player.getEffect(MobEffects.STRENGTH);
            if (current == null || current.getDuration() < 120 || current.getAmplifier() < 1) {
                player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 220, 1, true, false, true));
            }
        } else {
            MobEffectInstance current = player.getEffect(MobEffects.STRENGTH);
            if (current != null && current.isAmbient() && current.getDuration() <= 220) {
                player.removeEffect(MobEffects.STRENGTH);
            }
        }

        // --- CHESTPLATE: Knockback Resist (1.0 = fully negated) ---
        boolean kbEnabled = AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.CHEST, MekSuitUpgrade.KNOCKBACK_RESIST);
        syncTransientModifier(player, Attributes.KNOCKBACK_RESISTANCE, MOD_KNOCKBACK_RESIST,
                kbEnabled, 1.0, AttributeModifier.Operation.ADD_VALUE);
        syncTransientModifier(player, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, MOD_EXPLOSION_KNOCKBACK_RESIST,
                kbEnabled, 1.0, AttributeModifier.Operation.ADD_VALUE);

        // --- CHESTPLATE: Creative Flight (Survival & Adventure modes) ---
        boolean survivalOrAdventure = !player.getAbilities().instabuild && !player.isSpectator();
        boolean flightEnabled = AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.CHEST, MekSuitUpgrade.CREATIVE_FLIGHT)
                && survivalOrAdventure;
        syncTransientModifier(player, NeoForgeMod.CREATIVE_FLIGHT, MOD_CREATIVE_FLIGHT,
                flightEnabled, 1.0, AttributeModifier.Operation.ADD_VALUE);
        if (survivalOrAdventure) {
            float targetFlySpeed = flightEnabled ? (0.05F * AioMekArmorItem.getSuitFlightSpeedLevel(player)) : 0.05F;
            if (Float.compare(player.getAbilities().getFlyingSpeed(), targetFlySpeed) != 0) {
                player.getAbilities().setFlyingSpeed(targetFlySpeed);
                player.onUpdateAbilities();
            }
        }

        // --- HELMET: Luck Module Chip (+10.0 Luck attribute, 40 FE/t batched every 10t) ---
        boolean luckRequested = AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.HEAD, MekSuitUpgrade.LUCK);
        boolean luckActive = false;
        if (luckRequested) {
            if (player.getAbilities().instabuild) {
                luckActive = true;
            } else if (AioMekArmorItem.getTotalSuitEnergy(player) >= 40) {
                luckActive = true;
                if (player.tickCount % PASSIVE_ENERGY_BATCH_TICKS == 0 && player.containerMenu.getCarried().isEmpty()) {
                    AioMekArmorItem.consumeSuitEnergy(player, 40 * PASSIVE_ENERGY_BATCH_TICKS);
                }
            }
        }
        syncTransientModifier(player, Attributes.LUCK, MOD_LUCK,
                luckActive, 10.0, AttributeModifier.Operation.ADD_VALUE);

        // --- HELMET: Telemetry Visor Chip (5 FE/t batched every 10t) ---
        if (AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.HEAD, MekSuitUpgrade.TELEMETRY_VISOR)
                && !player.getAbilities().instabuild
                && player.tickCount % PASSIVE_ENERGY_BATCH_TICKS == 0
                && player.containerMenu.getCarried().isEmpty()) {
            AioMekArmorItem.consumeSuitEnergy(player, 5 * PASSIVE_ENERGY_BATCH_TICKS);
        }

        // --- HELMET: Tactical Bodycam Chip (server-authoritative range, security, bandwidth, and FE upkeep) ---
        BodycamServerManager.tickServerPlayer(player);

        // --- LEGGINGS: Speed (1x to 10x selectable in Suit Terminal UI) ---
        boolean speedEnabled = AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.LEGS, MekSuitUpgrade.SPEED);
        int speedLevel = AioMekArmorItem.getSuitSpeedLevel(player);
        double speedBonus = speedLevel - 1.0;
        syncTransientModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED_BOOST,
                speedEnabled && speedBonus > 0.0, speedBonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        // --- LEGGINGS: Step-Up (stepHeight = 1.25 -> base 0.6 + 0.65) ---
        boolean stepUpEnabled = AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.LEGS, MekSuitUpgrade.STEP_UP);
        syncTransientModifier(player, Attributes.STEP_HEIGHT, MOD_STEP_UP,
                stepUpEnabled, 0.65, AttributeModifier.Operation.ADD_VALUE);

        // --- BOOTS: Soul Speed III on Soul Sand / Soul Soil ---
        boolean onSoulBlock = player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement()).is(BlockTags.SOUL_SPEED_BLOCKS);
        boolean soulSpeedActive = onSoulBlock && AioMekArmorItem.isUpgradeEnabledInSlot(player, EquipmentSlot.FEET, MekSuitUpgrade.SOUL_SPEED);
        syncTransientModifier(player, Attributes.MOVEMENT_SPEED, MOD_SOUL_SPEED,
                soulSpeedActive, 0.0615, AttributeModifier.Operation.ADD_VALUE);

        // --- CHESTPLATE: True Invisibility (Solar/Nuclear) vs Standard Invisibility ---
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        boolean invisRequested = chest.getItem() instanceof AioMekArmorItem
                && AioMekArmorItem.getUpgradeData(chest).isEnabled(MekSuitUpgrade.INVISIBILITY);
        boolean trueInvisActive = false;
        if (invisRequested) {
            boolean hasGenerator = AioMekArmorItem.getChargeModule(chest).supportsInventoryPowerSharing();
            int feCost = hasGenerator
                    ? CommonConfig.getMekSuitTrueInvisibilityFePerTick()
                    : CommonConfig.getMekSuitStandardInvisibilityFePerTick();
            boolean creative = player.getAbilities().instabuild;
            if (creative || AioMekArmorItem.getTotalSuitEnergy(player) >= feCost) {
                if (!creative && feCost > 0
                        && player.tickCount % PASSIVE_ENERGY_BATCH_TICKS == 0
                        && player.containerMenu.getCarried().isEmpty()) {
                    AioMekArmorItem.consumeSuitEnergy(player, feCost * PASSIVE_ENERGY_BATCH_TICKS);
                }
                MobEffectInstance curInvis = player.getEffect(MobEffects.INVISIBILITY);
                if (curInvis == null || curInvis.getDuration() < 30) {
                    player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, true, false, false));
                }
                if (hasGenerator) {
                    trueInvisActive = true;
                    if (player.tickCount % 5 == 0) {
                        AABB scan = player.getBoundingBox().inflate(32.0);
                        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, scan)) {
                            if (mob.getTarget() == player) {
                                mob.setTarget(null);
                            }
                        }
                    }
                }
            } else {
                MobEffectInstance curInvis = player.getEffect(MobEffects.INVISIBILITY);
                if (curInvis != null && curInvis.isAmbient() && curInvis.getDuration() <= 60) {
                    player.removeEffect(MobEffects.INVISIBILITY);
                }
            }
        } else {
            MobEffectInstance curInvis = player.getEffect(MobEffects.INVISIBILITY);
            if (curInvis != null && curInvis.isAmbient() && curInvis.getDuration() <= 60) {
                player.removeEffect(MobEffects.INVISIBILITY);
            }
        }
        syncTransientModifier(player, Attributes.WAYPOINT_TRANSMIT_RANGE, MOD_WAYPOINT_STEALTH,
                trueInvisActive, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static void syncTransientModifier(
            ServerPlayer player,
            Holder<Attribute> attribute,
            Identifier modifierId,
            boolean active,
            double amount,
            AttributeModifier.Operation operation
    ) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;

        AttributeModifier existing = instance.getModifier(modifierId);
        if (active) {
            if (existing == null || Double.compare(existing.amount(), amount) != 0 || existing.operation() != operation) {
                if (existing != null) {
                    instance.removeModifier(modifierId);
                }
                instance.addTransientModifier(new AttributeModifier(modifierId, amount, operation));
            }
        } else if (existing != null) {
            instance.removeModifier(modifierId);
        }
    }

    /**
     * Data-driven Auto-Feed (Helmet module):
     * - Triggers when player needs food (foodLevel < 20)
     * - Scans main inventory & hotbar for valid foods matching #c:foods or carrying DataComponents.FOOD
     * - Explicitly excludes potions (#c:potions, PotionItem, DataComponents.POTION_CONTENTS, magic/ominous drinks)
     * - Consumes via ItemStack#finishUsingItem (preserving modded food callbacks & container remainders)
     * - Drains a small FE cost from the suit's energy buffer and syncs inventory immediately
     */
    private static void tickAutoFeed(ServerPlayer player) {
        FoodData foodData = player.getFoodData();
        if (!foodData.needsFood()) return;

        boolean creative = player.getAbilities().instabuild;
        if (!creative && AioMekArmorItem.getTotalSuitEnergy(player) < AUTO_FEED_FE_COST) {
            return;
        }

        int missingHunger = 20 - foodData.getFoodLevel();
        Inventory inv = player.getInventory();
        int bestSlot = -1;
        int bestScore = Integer.MIN_VALUE;

        for (int i = 0; i < 36; i++) {
            ItemStack stack = inv.getItem(i);
            if (!isValidAutoFeedFood(stack)) continue;

            FoodProperties food = stack.get(DataComponents.FOOD);
            if (food == null || food.nutrition() <= 0) continue;

            // Prefer foods whose nutrition closely matches missing hunger without excessive waste
            int waste = Math.max(0, food.nutrition() - missingHunger);
            int score = food.nutrition() * 10 - waste * 12;
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }

        if (bestSlot < 0) return;

        ItemStack foodStack = inv.getItem(bestSlot);
        FoodProperties food = foodStack.get(DataComponents.FOOD);
        if (food == null) return;

        int countBefore = foodStack.getCount();
        int foodBefore = foodData.getFoodLevel();
        float satBefore = foodData.getSaturationLevel();

        ItemStack afterUse;
        if (foodStack.has(DataComponents.CONSUMABLE)) {
            // Standard 26.1.2 consumption pipeline: applies FoodProperties, modded Consumable effects,
            // decrements stack by 1, and converts UseRemainder (bowls/bottles) cleanly.
            afterUse = foodStack.finishUsingItem(player.level(), player);
            // Safety fallback in case a custom modded food didn't apply nutrition or decrement stack
            if (afterUse.getCount() == countBefore && !player.hasInfiniteMaterials()) {
                if (foodData.getFoodLevel() == foodBefore && Float.compare(foodData.getSaturationLevel(), satBefore) == 0) {
                    foodData.eat(food);
                }
                afterUse = consumeManuallyWithRemainder(player, inv, afterUse, countBefore);
            }
        } else {
            foodData.eat(food);
            afterUse = consumeManuallyWithRemainder(player, inv, foodStack, countBefore);
            player.level().playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.GENERIC_EAT,
                    SoundSource.PLAYERS,
                    0.5F,
                    1.0F + (player.getRandom().nextFloat() - 0.5F) * 0.2F
            );
        }

        inv.setItem(bestSlot, afterUse);
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();

        if (!creative) {
            AioMekArmorItem.consumeSuitEnergy(player, AUTO_FEED_FE_COST);
        }
    }

    private static ItemStack consumeManuallyWithRemainder(ServerPlayer player, Inventory inv, ItemStack stack, int countBefore) {
        UseRemainder remainder = stack.get(DataComponents.USE_REMAINDER);
        if (!player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        if (remainder != null) {
            return remainder.convertIntoRemainder(stack, countBefore, player.hasInfiniteMaterials(), extra -> {
                if (!inv.add(extra)) {
                    player.drop(extra, false);
                }
            });
        }
        return stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    private static boolean isValidAutoFeedFood(ItemStack stack) {
        if (stack.isEmpty()) return false;
        // Explicitly exclude potions and modded brews
        if (stack.is(C_POTIONS_TAG)
                || stack.getItem() instanceof PotionItem
                || stack.has(DataComponents.POTION_CONTENTS)
                || stack.is(Tags.Items.DRINKS_MAGIC)
                || stack.is(Tags.Items.DRINKS_OMINOUS)) {
            return false;
        }
        if (isUndesirableAutoFeedItem(stack.getItem())) {
            return false;
        }
        // Data-driven food check: matches #c:foods OR carries DataComponents.FOOD
        boolean isTaggedFood = stack.is(Tags.Items.FOODS);
        FoodProperties food = stack.get(DataComponents.FOOD);
        return (isTaggedFood || food != null) && food != null && food.nutrition() > 0;
    }

    private static boolean isUndesirableAutoFeedItem(Item item) {
        return item == Items.ROTTEN_FLESH
                || item == Items.SPIDER_EYE
                || item == Items.PUFFERFISH
                || item == Items.POISONOUS_POTATO
                || item == Items.CHORUS_FRUIT
                || item == Items.SUSPICIOUS_STEW
                || item == Items.ENCHANTED_GOLDEN_APPLE
                || item == Items.GOLDEN_APPLE;
    }

    /**
     * Liquid Walking (Boots): detects water or lava directly beneath the player's footprint
     * and supports the player smoothly on top of the liquid surface (hold Shift to dive).
     */
    private static void tickLiquidWalking(Player player) {
        if (player.isShiftKeyDown() || player.isUnderWater() || player.getAbilities().flying || player.isSpectator()) {
            return;
        }
        Level level = player.level();
        AABB box = player.getBoundingBox();
        double minX = box.minX + 0.05;
        double maxX = box.maxX - 0.05;
        double minZ = box.minZ + 0.05;
        double maxZ = box.maxZ - 0.05;

        double[] xs = new double[]{minX, maxX};
        double[] zs = new double[]{minZ, maxZ};
        double[] ys = new double[]{player.getY() - 0.15, player.getY() + 0.1};

        double highestSurface = Double.NEGATIVE_INFINITY;
        boolean foundLava = false;

        for (double checkY : ys) {
            int by = (int) Math.floor(checkY);
            for (double cx : xs) {
                int bx = (int) Math.floor(cx);
                for (double cz : zs) {
                    int bz = (int) Math.floor(cz);
                    BlockPos pos = new BlockPos(bx, by, bz);
                    FluidState fluid = level.getFluidState(pos);
                    if (fluid.isEmpty()) continue;
                    boolean isWater = fluid.is(FluidTags.WATER);
                    boolean isLava = fluid.is(FluidTags.LAVA);
                    if (!isWater && !isLava) continue;

                    FluidState above = level.getFluidState(pos.above());
                    if (!above.isEmpty()) continue;

                    double surfaceY = pos.getY() + fluid.getHeight(level, pos);
                    if (player.getY() >= surfaceY - 0.65 && player.getY() <= surfaceY + 0.18) {
                        if (surfaceY > highestSurface) {
                            highestSurface = surfaceY;
                        }
                        if (isLava) {
                            foundLava = true;
                        }
                    }
                }
            }
        }

        if (highestSurface > Double.NEGATIVE_INFINITY) {
            Vec3 vel = player.getDeltaMovement();
            if (vel.y <= 0.05) {
                double targetY = Math.max(player.getY(), highestSurface);
                if (player.getY() < highestSurface + 0.08) {
                    player.setPos(player.getX(), targetY, player.getZ());
                    player.setDeltaMovement(vel.x, 0.0, vel.z);
                    player.setOnGround(true);
                    player.fallDistance = 0.0F;
                }
            }
            if (foundLava && player.isOnFire()) {
                player.clearFire();
            }
        }
    }

    private static boolean isStandingOnLava(Player player) {
        Level level = player.level();
        FluidState fluid = level.getFluidState(BlockPos.containing(player.getX(), player.getY() - 0.15, player.getZ()));
        if (fluid.isEmpty()) {
            fluid = level.getFluidState(player.blockPosition());
        }
        return fluid.is(FluidTags.LAVA);
    }

    private static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        if (!CommonConfig.isMekSuitHarvestAboveNetherite()) return;
        Player player = event.getEntity();
        if (!AioMekArmorItem.isWearingFullPoweredSuit(player)) return;

        BlockState state = event.getTargetBlock();
        float destroySpeed = state.getDestroySpeed(event.getLevel(), event.getPos());
        if (destroySpeed >= 0.0F) {
            event.setCanHarvest(true);
        }
    }

    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (!AioMekArmorItem.isWearingFullPoweredSuit(player)) return;

        double mult = CommonConfig.getMekSuitBreakingPowerMultiplier();
        if (mult <= 1.0) return;

        float currentSpeed = event.getNewSpeed();
        float boosted = (float) (Math.max(currentSpeed, 6.0F) * mult);
        event.setNewSpeed(boosted);
    }

    private static void onBreakBlock(BreakBlockEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()) return;
        Player player = event.getPlayer();
        if (player == null || player.getAbilities().instabuild) return;
        if (!AioMekArmorItem.isWearingFullPoweredSuit(player)) return;

        int cost = CommonConfig.getMekSuitMiningFeCost();
        if (cost > 0) {
            AioMekArmorItem.consumeSuitEnergy(player, cost);
        }
    }
}
