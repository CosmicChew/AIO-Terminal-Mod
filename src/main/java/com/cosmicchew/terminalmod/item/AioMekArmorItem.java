package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.config.CommonConfig;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.init.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.neoforge.transfer.access.ItemAccess;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * 4-piece FE-powered AIO Mek Suit armor item.
 * - Stores 10,000,000 FE per piece (40,000,000 FE total)
 * - Energy-based damage shielding (never breaks; drops to unpowered base protection when at 0 FE)
 * - Chestplate supports modular charging upgrades (Standard / Solar / Nuclear)
 * - Helmet provides built-in Handheld Terminal hotkey access
 */
public class AioMekArmorItem extends Item {
    public static final int MAX_ENERGY = 10_000_000;
    public static final int MAX_CHARGE_RATE = 500_000;
    public static final int TERMINAL_OPEN_COST = 100;

    public static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public static final ResourceKey<EquipmentAsset> EQUIPMENT_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_mek"));

    public static final ArmorMaterial AIO_MEK_MATERIAL = createMaterial();

    /** Wired by ClientModEvents to report the player's currently bound Mek Terminal hotkey without loading client classes on server. */
    public static Supplier<String> boundTerminalKeySupplier = () -> "M";

    private static ArmorMaterial createMaterial() {
        Map<ArmorType, Integer> defense = new EnumMap<>(ArmorType.class);
        // Base unpowered protection when out of FE (powered pieces absorb damage via FE shielding)
        defense.put(ArmorType.BOOTS, 6);
        defense.put(ArmorType.LEGGINGS, 12);
        defense.put(ArmorType.CHESTPLATE, 16);
        defense.put(ArmorType.HELMET, 6);
        defense.put(ArmorType.BODY, 6);
        return new ArmorMaterial(
                45,
                defense,
                20,
                SoundEvents.ARMOR_EQUIP_NETHERITE,
                6.0F,
                0.2F,
                ModTags.Items.commonItemTag("plates/titanium"),
                EQUIPMENT_ASSET
        );
    }

    private final ArmorType armorType;

    public AioMekArmorItem(ArmorType armorType, Properties properties) {
        super(properties);
        this.armorType = armorType;
    }

    public ArmorType getArmorType() {
        return armorType;
    }

    public AioMekArmorEnergyHandler getEnergyHandler(ItemAccess access) {
        return new AioMekArmorEnergyHandler(access);
    }

    public static int getStoredEnergy(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem)) return 0;
        return stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
    }

    public static void setStoredEnergy(ItemStack stack, int energy) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem)) return;
        int clamped = Math.max(0, Math.min(energy, MAX_ENERGY));
        if (getStoredEnergy(stack) == clamped) return;
        stack.set(ModDataComponents.STORED_ENERGY.get(), clamped);
    }

    public static int addEnergy(ItemStack stack, int amount) {
        if (amount <= 0 || stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem)) return 0;
        int current = getStoredEnergy(stack);
        int added = Math.min(amount, MAX_ENERGY - current);
        if (added > 0) {
            setStoredEnergy(stack, current + added);
        }
        return added;
    }

    public static int consumeEnergy(ItemStack stack, int amount) {
        if (amount <= 0 || stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem)) return 0;
        int current = getStoredEnergy(stack);
        int taken = Math.min(amount, current);
        if (taken > 0) {
            setStoredEnergy(stack, current - taken);
        }
        return taken;
    }

    public static SuitChargeModule getChargeModule(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem)) return SuitChargeModule.STANDARD;
        return stack.getOrDefault(ModDataComponents.SUIT_CHARGE_MODULE.get(), SuitChargeModule.STANDARD);
    }

    public static void setChargeModule(ItemStack stack, SuitChargeModule module) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem)) return;
        stack.set(ModDataComponents.SUIT_CHARGE_MODULE.get(), module);
    }

    public static MekSuitUpgradeData getUpgradeData(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem armorItem)) return MekSuitUpgradeData.EMPTY;
        MekSuitUpgradeData raw = stack.getOrDefault(ModDataComponents.MEK_SUIT_UPGRADES.get(), MekSuitUpgradeData.EMPTY);
        int allowedMask = MekSuitUpgrade.getAllowedMask(armorItem.getArmorType());
        int filteredInstalled = raw.installedMask() & allowedMask;
        int filteredEnabled = raw.enabledMask() & filteredInstalled;
        int sonar = (filteredInstalled & MekSuitUpgrade.SONAR_PULSE.bit()) != 0
                ? raw.sonarMode()
                : SonarPulseMode.OFF.ordinal();
        int telemetryMode = (filteredInstalled & MekSuitUpgrade.TELEMETRY_VISOR.bit()) != 0
                ? raw.telemetryTargetMode()
                : TelemetryTargetMode.ALL.ordinal();
        if (filteredInstalled == raw.installedMask() && filteredEnabled == raw.enabledMask()
                && sonar == raw.sonarMode() && telemetryMode == raw.telemetryTargetMode()) {
            return raw;
        }
        return new MekSuitUpgradeData(filteredInstalled, filteredEnabled, raw.speedLevel(), sonar, raw.flightSpeedLevel(), telemetryMode);
    }

    public static void setUpgradeData(ItemStack stack, MekSuitUpgradeData data) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem armorItem)) return;
        if (data == null) {
            stack.set(ModDataComponents.MEK_SUIT_UPGRADES.get(), MekSuitUpgradeData.EMPTY);
            return;
        }
        int allowedMask = MekSuitUpgrade.getAllowedMask(armorItem.getArmorType());
        int filteredInstalled = data.installedMask() & allowedMask;
        int filteredEnabled = data.enabledMask() & filteredInstalled;
        int sonar = (filteredInstalled & MekSuitUpgrade.SONAR_PULSE.bit()) != 0
                ? data.sonarMode()
                : SonarPulseMode.OFF.ordinal();
        int telemetryMode = (filteredInstalled & MekSuitUpgrade.TELEMETRY_VISOR.bit()) != 0
                ? data.telemetryTargetMode()
                : TelemetryTargetMode.ALL.ordinal();
        stack.set(ModDataComponents.MEK_SUIT_UPGRADES.get(),
                new MekSuitUpgradeData(filteredInstalled, filteredEnabled, data.speedLevel(), sonar, data.flightSpeedLevel(), telemetryMode));
    }

    /**
     * Aggregates installed/enabled upgrade cards and speed scaling across all equipped AIO Mek Suit pieces.
     */
    public static MekSuitUpgradeData getAggregatedSuitUpgrades(Player player) {
        int installed = 0;
        int enabled = 0;
        int speedLevel = MekSuitUpgradeData.DEFAULT_SPEED;
        boolean foundSpeed = false;
        int sonarMode = SonarPulseMode.OFF.ordinal();
        boolean foundSonar = false;
        int flightSpeedLevel = MekSuitUpgradeData.DEFAULT_FLIGHT_SPEED;
        boolean foundFlightSpeed = false;
        int telemetryTargetMode = TelemetryTargetMode.ALL.ordinal();
        boolean foundTelemetry = false;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof AioMekArmorItem) {
                MekSuitUpgradeData data = getUpgradeData(stack);
                installed |= data.installedMask();
                enabled |= data.enabledMask();
                if (!foundSpeed && data.isInstalled(MekSuitUpgrade.SPEED)) {
                    speedLevel = data.speedLevel();
                    foundSpeed = true;
                }
                if (!foundSonar && data.isInstalled(MekSuitUpgrade.SONAR_PULSE)) {
                    sonarMode = data.sonarMode();
                    foundSonar = true;
                }
                if (!foundFlightSpeed && data.isInstalled(MekSuitUpgrade.CREATIVE_FLIGHT)) {
                    flightSpeedLevel = data.flightSpeedLevel();
                    foundFlightSpeed = true;
                }
                if (!foundTelemetry && data.isInstalled(MekSuitUpgrade.TELEMETRY_VISOR)) {
                    telemetryTargetMode = data.telemetryTargetMode();
                    foundTelemetry = true;
                }
            }
        }
        return new MekSuitUpgradeData(installed, enabled, speedLevel, sonarMode, flightSpeedLevel, telemetryTargetMode);
    }

    private static <T> T findInstalledUpgradeValue(Player player, MekSuitUpgrade upgrade, T defaultValue, Function<MekSuitUpgradeData, T> extractor) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof AioMekArmorItem) {
                MekSuitUpgradeData data = getUpgradeData(stack);
                if (data.isInstalled(upgrade)) {
                    return extractor.apply(data);
                }
            }
        }
        return defaultValue;
    }

    private static boolean updateInstalledUpgrade(Player player, MekSuitUpgrade upgrade, UnaryOperator<MekSuitUpgradeData> updater) {
        boolean updated = false;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof AioMekArmorItem) {
                MekSuitUpgradeData data = getUpgradeData(stack);
                if (data.isInstalled(upgrade)) {
                    setUpgradeData(stack, updater.apply(data));
                    updated = true;
                }
            }
        }
        return updated;
    }

    public static boolean isUpgradeInstalled(Player player, MekSuitUpgrade upgrade) {
        return findInstalledUpgradeValue(player, upgrade, false, data -> true);
    }

    public static boolean isUpgradeEnabledInSlot(Player player, EquipmentSlot slot, MekSuitUpgrade upgrade) {
        ItemStack stack = player.getItemBySlot(slot);
        return stack.getItem() instanceof AioMekArmorItem && getUpgradeData(stack).isEnabled(upgrade);
    }

    public static boolean isUpgradeEnabled(Player player, MekSuitUpgrade upgrade) {
        return findInstalledUpgradeValue(player, upgrade, false, data -> data.isEnabled(upgrade));
    }

    public static int getSuitSpeedLevel(Player player) {
        return findInstalledUpgradeValue(player, MekSuitUpgrade.SPEED, MekSuitUpgradeData.DEFAULT_SPEED, MekSuitUpgradeData::speedLevel);
    }

    public static boolean toggleSuitUpgrade(Player player, MekSuitUpgrade upgrade) {
        boolean nextEnabled = !isUpgradeEnabled(player, upgrade);
        return updateInstalledUpgrade(player, upgrade, data -> data.withEnabled(upgrade, nextEnabled));
    }

    public static boolean setSuitSpeedLevel(Player player, int level) {
        return updateInstalledUpgrade(player, MekSuitUpgrade.SPEED, data -> data.withSpeedLevel(level));
    }

    public static int getSuitFlightSpeedLevel(Player player) {
        return findInstalledUpgradeValue(player, MekSuitUpgrade.CREATIVE_FLIGHT, MekSuitUpgradeData.DEFAULT_FLIGHT_SPEED, MekSuitUpgradeData::flightSpeedLevel);
    }

    public static boolean setSuitFlightSpeedLevel(Player player, int level) {
        return updateInstalledUpgrade(player, MekSuitUpgrade.CREATIVE_FLIGHT, data -> data.withFlightSpeedLevel(level));
    }

    public static SonarPulseMode getSonarPulseMode(Player player) {
        return findInstalledUpgradeValue(player, MekSuitUpgrade.SONAR_PULSE, SonarPulseMode.OFF, MekSuitUpgradeData::getSonarPulseMode);
    }

    public static boolean setSonarPulseMode(Player player, SonarPulseMode mode) {
        return updateInstalledUpgrade(player, MekSuitUpgrade.SONAR_PULSE, data -> data.withSonarPulseMode(mode));
    }

    public static TelemetryTargetMode getTelemetryTargetMode(Player player) {
        return findInstalledUpgradeValue(player, MekSuitUpgrade.TELEMETRY_VISOR, TelemetryTargetMode.ALL, MekSuitUpgradeData::getTelemetryTargetMode);
    }

    public static boolean setTelemetryTargetMode(Player player, TelemetryTargetMode mode) {
        return updateInstalledUpgrade(player, MekSuitUpgrade.TELEMETRY_VISOR, data -> data.withTelemetryTargetMode(mode));
    }

    public static BodycamLinkData getBodycamLinkData(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem armor) || armor.getArmorType() != ArmorType.HELMET) {
            return BodycamLinkData.EMPTY;
        }
        return stack.getOrDefault(ModDataComponents.BODYCAM_LINK_DATA.get(), BodycamLinkData.EMPTY);
    }

    public static void setBodycamLinkData(ItemStack stack, BodycamLinkData data) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AioMekArmorItem armor) || armor.getArmorType() != ArmorType.HELMET) {
            return;
        }
        stack.set(ModDataComponents.BODYCAM_LINK_DATA.get(), data != null ? data : BodycamLinkData.EMPTY);
    }

    public static boolean hasBodycamHardware(Player player) {
        if (player == null) return false;
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!(helmet.getItem() instanceof AioMekArmorItem armor) || armor.getArmorType() != ArmorType.HELMET) {
            return false;
        }
        if (!getUpgradeData(helmet).isInstalled(MekSuitUpgrade.TACTICAL_BODYCAM)) {
            return false;
        }
        return getBodycamLinkData(helmet).cardInstalled();
    }

    public static ItemStack createChargedStack(AioMekArmorItem item, SuitChargeModule module) {
        ItemStack stack = new ItemStack(item);
        setStoredEnergy(stack, MAX_ENERGY);
        if (module != null && module != SuitChargeModule.STANDARD) {
            setChargeModule(stack, module);
        }
        return stack;
    }

    public static boolean isWearingFullSuit(Player player) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!(player.getItemBySlot(slot).getItem() instanceof AioMekArmorItem)) {
                return false;
            }
        }
        return true;
    }

    public static long getTotalSuitEnergy(Player player) {
        long total = 0L;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof AioMekArmorItem) {
                total += getStoredEnergy(stack);
            }
        }
        return total;
    }

    /**
     * Returns the percentage (0..100) of total FE across equipped AIO Mek Suit armor pieces,
     * or -1 if the player is not wearing any AIO Mek Suit armor pieces.
     */
    public static int getSuitEnergyPercent(Player player) {
        long total = 0L;
        long maxTotal = 0L;
        int pieces = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof AioMekArmorItem) {
                total += getStoredEnergy(stack);
                maxTotal += MAX_ENERGY;
                pieces++;
            }
        }
        if (pieces == 0 || maxTotal <= 0L) return -1;
        return (int) Math.min(100L, (total * 100L) / maxTotal);
    }

    public static String resolveCrosshairTargetName(Player player, net.minecraft.world.level.Level level) {
        if (player == null || level == null) return "";
        net.minecraft.world.phys.HitResult hit = net.minecraft.world.entity.projectile.ProjectileUtil.getHitResultOnViewVector(
                player, e -> !e.isSpectator() && e.isPickable(), 6.0
        );
        if (hit instanceof net.minecraft.world.phys.EntityHitResult ehr) {
            return ehr.getEntity().getName().getString();
        }
        if (hit instanceof net.minecraft.world.phys.BlockHitResult bhr
                && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            net.minecraft.world.level.block.state.BlockState st = level.getBlockState(bhr.getBlockPos());
            if (!st.isAir()) {
                return st.getBlock().getName().getString();
            }
        }
        return "";
    }

    public static boolean isWearingFullPoweredSuit(Player player) {
        if (!isWearingFullSuit(player)) return false;
        int minNeeded = Math.max(1, CommonConfig.getMekSuitMiningFeCost());
        return getTotalSuitEnergy(player) >= minNeeded;
    }

    /**
     * Drains up to {@code amount} FE distributed across all worn Mek Suit pieces.
     * Returns actual FE drained.
     */
    public static int consumeSuitEnergy(Player player, int amount) {
        if (amount <= 0) return 0;
        int remaining = amount;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (remaining <= 0) break;
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof AioMekArmorItem) {
                remaining -= consumeEnergy(stack, remaining);
            }
        }
        return amount - remaining;
    }

    /**
     * Distributes {@code amount} FE across all worn Mek Suit pieces evenly, spilling surplus to remaining pieces.
     */
    public static int distributeSuitEnergy(net.minecraft.world.entity.LivingEntity entity, int amount) {
        if (entity == null || amount <= 0) return 0;
        int remaining = amount;
        // Pass 1: fair share per piece
        int share = Math.max(1, remaining / 4);
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (remaining <= 0) break;
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.getItem() instanceof AioMekArmorItem) {
                remaining -= addEnergy(stack, Math.min(share, remaining));
            }
        }
        // Pass 2: spill any surplus into pieces that still need energy
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (remaining <= 0) break;
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.getItem() instanceof AioMekArmorItem) {
                remaining -= addEnergy(stack, remaining);
            }
        }
        return amount - remaining;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return EnergyChargeHelper.shouldReequip(oldStack, newStack, slotChanged);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int stored = getStoredEnergy(stack);
        return Math.round((float) Math.min(stored, MAX_ENERGY) * 13.0F / (float) MAX_ENERGY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int stored = getStoredEnergy(stack);
        float pct = (float) stored / (float) MAX_ENERGY;
        if (pct > 0.5F) return 0x00E5FF;
        if (pct > 0.15F) return 0xFFD43B;
        return 0xCC2929;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        int stored = getStoredEnergy(stack);
        double pct = (stored * 100.0) / MAX_ENERGY;

        tooltipAdder.accept(Component.literal("Energy: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format(Locale.US, "%,d / %,d FE (%.1f%%)", stored, MAX_ENERGY, pct))
                        .withStyle(stored > 0 ? ChatFormatting.AQUA : ChatFormatting.RED)));

        SuitChargeModule mod = getChargeModule(stack);
        String rateSuffix = switch (mod) {
            case SOLAR -> String.format(Locale.US, " (+%,d FE/t Daylight)", CommonConfig.getMekSuitSolarFePerTick());
            case NUCLEAR -> String.format(Locale.US, " (+%,d FE/t Always)", CommonConfig.getMekSuitNuclearFePerTick());
            default -> "";
        };
        tooltipAdder.accept(Component.literal("Charge Tier: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(mod.getDisplayName() + rateSuffix).withStyle(mod.getColor(), ChatFormatting.BOLD)));
        if (mod.supportsInventoryPowerSharing()) {
            tooltipAdder.accept(Component.literal("• Inventory Power Sharing: ACTIVE (FE / AE / J)")
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltipAdder.accept(Component.literal("• Upgrade to Solar/Nuclear in AIO Workbench for Power Sharing")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }

        String keyName = boundTerminalKeySupplier.get();
        if (this.armorType == ArmorType.HELMET) {
            tooltipAdder.accept(Component.literal("Built-In Terminal: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Press [" + keyName + "] while worn").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
        } else {
            tooltipAdder.accept(Component.literal("Terminal Hotkey: ")
                    .withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("[" + keyName + "] (Requires Mek Helmet)").withStyle(ChatFormatting.GRAY)));
        }

        tooltipAdder.accept(Component.literal("• Energy Shielding: Absorbs damage with FE (Never Breaks)").withStyle(ChatFormatting.DARK_GRAY));
        tooltipAdder.accept(Component.literal(String.format(Locale.US, "• Full Set Bonus: %.1fx Speed & Above-Netherite Breaking Power",
                CommonConfig.getMekSuitBreakingPowerMultiplier())).withStyle(ChatFormatting.LIGHT_PURPLE));

        MekSuitUpgradeData upgrades = getUpgradeData(stack);
        int maxSlots = MekSuitUpgrade.getAllowedUpgrades(this.armorType).size();
        if (!upgrades.isEmpty()) {
            tooltipAdder.accept(Component.literal("Installed Modules (" + upgrades.installedCount() + "/" + maxSlots + "):")
                    .withStyle(ChatFormatting.AQUA));
            for (MekSuitUpgrade upgrade : MekSuitUpgrade.getAllowedUpgrades(this.armorType)) {
                if (upgrades.isInstalled(upgrade)) {
                    if (upgrade == MekSuitUpgrade.SONAR_PULSE) {
                        SonarPulseMode sm = upgrades.getSonarPulseMode();
                        tooltipAdder.accept(Component.literal("  • " + upgrade.getDisplayName() + " ")
                                .withStyle(upgrade.getChatColor())
                                .append(Component.literal("[" + sm.getDisplayName() + "]")
                                        .withStyle(sm.getChatColor(), ChatFormatting.BOLD)));
                    } else {
                        boolean on = upgrades.isEnabled(upgrade);
                        String extra = (upgrade == MekSuitUpgrade.SPEED) ? (" [" + upgrades.speedLevel() + "x]") : "";
                        tooltipAdder.accept(Component.literal("  • " + upgrade.getDisplayName() + extra + " ")
                                .withStyle(upgrade.getChatColor())
                                .append(Component.literal(on ? "[ON]" : "[OFF]")
                                        .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD)));
                    }
                }
            }
        } else {
            tooltipAdder.accept(Component.literal("• Modular Slots: 0/" + maxSlots + " Installed (Use AIO Workbench)")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }

        if (this.armorType == ArmorType.HELMET) {
            BodycamLinkData linkData = getBodycamLinkData(stack);
            if (linkData.cardInstalled()) {
                String cardLabel = linkData.dimensional() ? "Dimensional Squad Link" : "Squad Link Card";
                tooltipAdder.accept(Component.literal("  • " + cardLabel + " ")
                        .withStyle(linkData.dimensional() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA)
                        .append(Component.literal("[" + linkData.targets().size() + "/" + BodycamLinkData.MAX_TARGETS + " CH]")
                                .withStyle(linkData.hasTargets() ? ChatFormatting.GREEN : ChatFormatting.YELLOW, ChatFormatting.BOLD)));
            }
        }
    }
}
