package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AioWorkbenchBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.AioMekSwordItem;
import com.cosmicchew.terminalmod.item.BodycamLinkData;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.item.MekSuitUpgradeCardItem;
import com.cosmicchew.terminalmod.item.MekSuitUpgradeData;
import com.cosmicchew.terminalmod.item.MekSwordModuleData;
import com.cosmicchew.terminalmod.item.MindChipItem;
import com.cosmicchew.terminalmod.item.SquadLinkCardItem;
import com.cosmicchew.terminalmod.item.SuitChargeModule;
import com.cosmicchew.terminalmod.item.SwordEnchantModule;
import com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Dynamic per-piece container menu for the AIO Workbench:
 * - Slot 0: Gear Dock (accepts any {@link AioMekArmorItem} or {@link AioMekSwordItem})
 * - Slot 1: Charge Tier Upgrade Slot (accepts Solar Charging Module or Nuclear Core Module for any of the 4 suit pieces)
 * - Slots 2..8: Up to 7 dynamic module slots active strictly for the docked item:
 *   - Helmet (4): Nightvision, Auto-Feed, Waterbreathing, Sonar Pulse
 *   - Chestplate (5): Fire Resist, Knockback Resist, Strength, Creative Flight, Invisibility
 *   - Leggings (2): Step-Up, Speed
 *   - Boots (2): Liquid Walking, Soul Speed
 *   - AIO Mek Sword (7): Sharpness (V), Smite (V), Bane of Arthropods (V), Knockback (II), Fire Aspect (II), Looting (III), Sweeping Edge (III)
 *   - Empty (0): Tier slot & all module slots hidden/locked
 * - Slots 9..44: Player inventory & hotbar
 */
public class AioWorkbenchMenu extends AbstractContainerMenu {
    public static final int SLOT_SUIT = 0;
    public static final int SLOT_TIER = 1;
    public static final int MODULE_SLOT_COUNT = 8;
    public static final int HELMET_SQUAD_LINK_MODULE_INDEX = 7;
    public static final int UPGRADE_SLOT_START = 2;
    public static final int UPGRADE_SLOT_END = UPGRADE_SLOT_START + MODULE_SLOT_COUNT; // 10 (exclusive)
    public static final int PLAYER_INV_START = UPGRADE_SLOT_END; // 10
    public static final int PLAYER_INV_END = PLAYER_INV_START + 36; // 46

    public static final int IMAGE_WIDTH = 316;
    public static final int IMAGE_HEIGHT = 244;

    // Left panel Suit Dock & Charge Tier Upgrade slots
    public static final int SUIT_SLOT_X = 24;
    public static final int SUIT_SLOT_Y = 38;
    public static final int TIER_SLOT_X = 68;
    public static final int TIER_SLOT_Y = 38;

    // 8 dynamic module slots inside right panel (4 top, 4 bottom; 42px cards with 6px H-gap, 12px V-gap, 7px outer padding)
    public static final int[] MODULE_SLOT_X = new int[]{127, 175, 223, 271, 127, 175, 223, 271};
    public static final int[] MODULE_SLOT_Y = new int[]{47, 47, 47, 47, 97, 97, 97, 97};

    // Centered player inventory & hotbar
    public static final int INV_X = 77;
    public static final int INV_Y = 160;
    public static final int HOTBAR_Y = 218;

    private final Container suitContainer;
    private final SimpleContainer tierMirror;
    private final SimpleContainer upgradeMirror;
    private final Inventory playerInventory;
    @Nullable
    private final AioWorkbenchBlockEntity blockEntity;
    private boolean syncing = false;

    // Client-side constructor
    public AioWorkbenchMenu(int containerId, Inventory playerInventory, CompoundTag data) {
        this(containerId, playerInventory, getBlockEntityFromData(playerInventory.player, data));
    }

    // Server-side constructor
    public AioWorkbenchMenu(int containerId, Inventory playerInventory, @Nullable AioWorkbenchBlockEntity blockEntity) {
        super(ModMenuTypes.AIO_WORKBENCH_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.playerInventory = playerInventory;
        this.suitContainer = blockEntity != null ? blockEntity : new SimpleContainer(1);
        this.tierMirror = new SimpleContainer(1);
        this.upgradeMirror = new SimpleContainer(MODULE_SLOT_COUNT);

        // Slot 0: AIO Mek Suit / Sword Dock
        this.addSlot(new Slot(this.suitContainer, 0, SUIT_SLOT_X, SUIT_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof AioMekArmorItem
                        || stack.getItem() instanceof AioMekSwordItem
                        || stack.getItem() instanceof MindChipItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                syncAllSlotsFromSuit();
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                super.onTake(player, stack);
                syncAllSlotsFromSuit();
            }
        });

        // Slot 1: Dedicated Charge Tier Upgrade Slot (valid for all 4 AIO Mek Suit pieces)
        this.addSlot(new Slot(this.tierMirror, 0, TIER_SLOT_X, TIER_SLOT_Y) {
            @Override
            public boolean isActive() {
                return !getDockedSuit().isEmpty() && getDockedSuit().getItem() instanceof AioMekArmorItem;
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                if (!isActive()) return false;
                return isTierUpgradeItem(stack);
            }

            @Override
            public boolean mayPickup(Player p) {
                return isActive();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                if (!syncing) {
                    applyTierSlotToSuit(this.getItem());
                }
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                super.onTake(player, stack);
                if (!syncing) {
                    applyTierSlotToSuit(this.getItem());
                }
            }
        });

        // Slots 2..9: Dynamic Modular Upgrade Slots matching the docked armor piece or AIO Mek Sword
        for (int i = 0; i < MODULE_SLOT_COUNT; i++) {
            final int slotIndex = i;
            this.addSlot(new Slot(this.upgradeMirror, slotIndex, MODULE_SLOT_X[slotIndex], MODULE_SLOT_Y[slotIndex]) {
                @Override
                public boolean isActive() {
                    if (isSwordDocked()) {
                        return getSwordModuleForSlot(slotIndex) != null;
                    }
                    return isHelmetSquadLinkSlot(slotIndex) || getUpgradeForSlot(slotIndex) != null;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    if (isSwordDocked()) {
                        SwordEnchantModule expected = getSwordModuleForSlot(slotIndex);
                        if (expected == null || SwordEnchantModule.fromStack(stack) != expected) {
                            return false;
                        }
                        return AioMekSwordItem.getModuleData(getDockedSuit()).canInstall(expected);
                    }
                    if (isHelmetSquadLinkSlot(slotIndex)) {
                        if (!(stack.getItem() instanceof SquadLinkCardItem)) return false;
                        ItemStack suit = getDockedSuit();
                        return !suit.isEmpty() && suit.getItem() instanceof AioMekArmorItem;
                    }
                    MekSuitUpgrade expected = getUpgradeForSlot(slotIndex);
                    if (expected == null) return false;
                    if (MekSuitUpgrade.fromStack(stack) != expected) return false;
                    ItemStack suit = getDockedSuit();
                    if (suit.isEmpty() || !(suit.getItem() instanceof AioMekArmorItem)) return false;
                    return !AioMekArmorItem.getUpgradeData(suit).isInstalled(expected);
                }

                @Override
                public boolean mayPickup(Player p) {
                    return isActive();
                }

                @Override
                public int getMaxStackSize() {
                    if (isSwordDocked()) {
                        SwordEnchantModule expected = getSwordModuleForSlot(slotIndex);
                        return expected != null ? expected.getMaxLevel() : 1;
                    }
                    return 1;
                }

                @Override
                public int getMaxStackSize(ItemStack stack) {
                    if (isSwordDocked()) {
                        SwordEnchantModule expected = getSwordModuleForSlot(slotIndex);
                        return expected != null ? expected.getMaxLevel() : 1;
                    }
                    return 1;
                }

                @Override
                public void setChanged() {
                    super.setChanged();
                    if (!syncing) {
                        applySlotChangeToSuit(slotIndex, this.getItem());
                    }
                }

                @Override
                public void onTake(Player player, ItemStack stack) {
                    super.onTake(player, stack);
                    if (!syncing) {
                        applySlotChangeToSuit(slotIndex, this.getItem());
                    }
                }
            });
        }

        // Player Inventory (3 rows x 9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }

        // Player Hotbar (1 row x 9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, INV_X + col * 18, HOTBAR_Y));
        }

        syncAllSlotsFromSuit();
    }

    @Nullable
    private static AioWorkbenchBlockEntity getBlockEntityFromData(Player player, CompoundTag data) {
        if (data != null && data.contains("BlockPos")) {
            BlockPos pos = BlockPos.of(data.getLongOr("BlockPos", 0L));
            if (player.level().getBlockEntity(pos) instanceof AioWorkbenchBlockEntity be) {
                return be;
            }
        }
        return null;
    }

    public static boolean isTierUpgradeItem(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(ModItems.MEK_SOLAR_MODULE.get()) || stack.is(ModItems.MEK_NUCLEAR_MODULE.get()));
    }

    private static SuitChargeModule moduleFromTierItem(ItemStack stack) {
        if (stack.is(ModItems.MEK_NUCLEAR_MODULE.get())) return SuitChargeModule.NUCLEAR;
        if (stack.is(ModItems.MEK_SOLAR_MODULE.get())) return SuitChargeModule.SOLAR;
        return SuitChargeModule.STANDARD;
    }

    private static ItemStack tierItemFromModule(SuitChargeModule module) {
        return switch (module) {
            case SOLAR -> new ItemStack(ModItems.MEK_SOLAR_MODULE.get());
            case NUCLEAR -> new ItemStack(ModItems.MEK_NUCLEAR_MODULE.get());
            default -> ItemStack.EMPTY;
        };
    }

    public ItemStack getDockedSuit() {
        return this.suitContainer.getItem(0);
    }

    @Nullable
    public ArmorType getDockedArmorType() {
        ItemStack suit = getDockedSuit();
        return (suit.getItem() instanceof AioMekArmorItem armor) ? armor.getArmorType() : null;
    }

    public boolean isSwordDocked() {
        ItemStack docked = getDockedSuit();
        return !docked.isEmpty() && docked.getItem() instanceof AioMekSwordItem;
    }

    public boolean isMindChipDocked() {
        ItemStack docked = getDockedSuit();
        return !docked.isEmpty() && docked.getItem() instanceof MindChipItem;
    }

    @Nullable
    public SwordEnchantModule getSwordModuleForSlot(int moduleIndex) {
        if (!isSwordDocked()) return null;
        return (moduleIndex >= 0 && moduleIndex < SwordEnchantModule.ALL.size())
                ? SwordEnchantModule.ALL.get(moduleIndex)
                : null;
    }

    public List<MekSuitUpgrade> getAllowedUpgradesForDockedSuit() {
        return MekSuitUpgrade.getAllowedUpgrades(getDockedArmorType());
    }

    public boolean isHelmetSquadLinkSlot(int moduleIndex) {
        return getDockedArmorType() == ArmorType.HELMET && moduleIndex == HELMET_SQUAD_LINK_MODULE_INDEX;
    }

    @Nullable
    public MekSuitUpgrade getUpgradeForSlot(int moduleIndex) {
        if (isHelmetSquadLinkSlot(moduleIndex)) return null;
        List<MekSuitUpgrade> allowed = getAllowedUpgradesForDockedSuit();
        return (moduleIndex >= 0 && moduleIndex < allowed.size()) ? allowed.get(moduleIndex) : null;
    }

    public void syncAllSlotsFromSuit() {
        if (syncing) return;
        syncing = true;
        try {
            ItemStack suit = getDockedSuit();
            boolean hasArmor = !suit.isEmpty() && suit.getItem() instanceof AioMekArmorItem;
            boolean hasSword = !suit.isEmpty() && suit.getItem() instanceof AioMekSwordItem;

            // Sync Tier Upgrade Slot
            if (hasArmor) {
                this.tierMirror.setItem(0, tierItemFromModule(AioMekArmorItem.getChargeModule(suit)));
            } else {
                this.tierMirror.setItem(0, ItemStack.EMPTY);
            }

            // Sync Modular Upgrade Card Slots
            if (hasSword) {
                MekSwordModuleData swordData = AioMekSwordItem.getModuleData(suit);
                for (int i = 0; i < MODULE_SLOT_COUNT; i++) {
                    if (i < SwordEnchantModule.ALL.size()) {
                        SwordEnchantModule mod = SwordEnchantModule.ALL.get(i);
                        int lvl = swordData.getLevel(mod);
                        this.upgradeMirror.setItem(i, lvl > 0 ? mod.createStack(lvl) : ItemStack.EMPTY);
                    } else {
                        this.upgradeMirror.setItem(i, ItemStack.EMPTY);
                    }
                }
            } else {
                List<MekSuitUpgrade> allowed = getAllowedUpgradesForDockedSuit();
                MekSuitUpgradeData data = hasArmor ? AioMekArmorItem.getUpgradeData(suit) : MekSuitUpgradeData.EMPTY;
                for (int i = 0; i < MODULE_SLOT_COUNT; i++) {
                    if (hasArmor && isHelmetSquadLinkSlot(i)) {
                        BodycamLinkData linkData = AioMekArmorItem.getBodycamLinkData(suit);
                        if (linkData.cardInstalled()) {
                            ItemStack cardStack = new ItemStack(linkData.dimensional()
                                    ? ModItems.DIMENSIONAL_SQUAD_LINK_CARD.get()
                                    : ModItems.SQUAD_LINK_CARD.get());
                            SquadLinkCardItem.setCardData(cardStack, linkData);
                            this.upgradeMirror.setItem(i, cardStack);
                        } else {
                            this.upgradeMirror.setItem(i, ItemStack.EMPTY);
                        }
                    } else if (i < allowed.size() && data.isInstalled(allowed.get(i))) {
                        this.upgradeMirror.setItem(i, allowed.get(i).createStack());
                    } else {
                        this.upgradeMirror.setItem(i, ItemStack.EMPTY);
                    }
                }
            }
        } finally {
            syncing = false;
        }
    }

    private void applyTierSlotToSuit(ItemStack slotStack) {
        ItemStack suit = getDockedSuit();
        if (suit.isEmpty() || !(suit.getItem() instanceof AioMekArmorItem)) {
            return;
        }
        SuitChargeModule nextModule = moduleFromTierItem(slotStack);
        SuitChargeModule current = AioMekArmorItem.getChargeModule(suit);
        if (current != nextModule) {
            // Mutates ONLY the SUIT_CHARGE_MODULE DataComponent — strictly preserving stored FE,
            // installed modular cards, toggle states, sonar mode, enchantments, and custom names.
            AioMekArmorItem.setChargeModule(suit, nextModule);
            this.suitContainer.setChanged();
            if (this.blockEntity != null && this.blockEntity.getLevel() != null && !this.blockEntity.getLevel().isClientSide()) {
                this.blockEntity.getLevel().playSound(
                        null,
                        this.blockEntity.getBlockPos(),
                        nextModule != SuitChargeModule.STANDARD ? SoundEvents.ANVIL_USE : SoundEvents.ITEM_PICKUP,
                        SoundSource.BLOCKS,
                        0.45F,
                        nextModule != SuitChargeModule.STANDARD ? 1.35F : 0.9F
                );
            }
        }
    }

    private void applySlotChangeToSuit(int moduleIndex, ItemStack slotStack) {
        ItemStack suit = getDockedSuit();
        if (suit.isEmpty()) {
            return;
        }
        if (suit.getItem() instanceof AioMekSwordItem) {
            SwordEnchantModule mod = getSwordModuleForSlot(moduleIndex);
            if (mod == null) return;
            int nextLevel = (!slotStack.isEmpty() && SwordEnchantModule.fromStack(slotStack) == mod)
                    ? Math.min(slotStack.getCount(), mod.getMaxLevel())
                    : 0;
            MekSwordModuleData current = AioMekSwordItem.getModuleData(suit);
            if (current.getLevel(mod) != nextLevel) {
                AioMekSwordItem.setModuleData(suit, current.withLevel(mod, nextLevel), this.playerInventory.player.registryAccess());
                this.suitContainer.setChanged();
                if (this.blockEntity != null && this.blockEntity.getLevel() != null && !this.blockEntity.getLevel().isClientSide()) {
                    this.blockEntity.getLevel().playSound(
                            null,
                            this.blockEntity.getBlockPos(),
                            nextLevel > 0 ? SoundEvents.UI_STONECUTTER_TAKE_RESULT : SoundEvents.ITEM_PICKUP,
                            SoundSource.BLOCKS,
                            0.45F,
                            nextLevel > 0 ? 1.4F : 0.9F
                    );
                }
            }
            return;
        }
        if (!(suit.getItem() instanceof AioMekArmorItem)) {
            return;
        }
        if (isHelmetSquadLinkSlot(moduleIndex)) {
            BodycamLinkData current = AioMekArmorItem.getBodycamLinkData(suit);
            BodycamLinkData next;
            if (!slotStack.isEmpty() && slotStack.getItem() instanceof SquadLinkCardItem cardItem) {
                BodycamLinkData cardData = SquadLinkCardItem.getCardData(slotStack);
                next = cardData.asInstalledOnHelmet(cardItem.isDimensional());
            } else {
                // Removing the Squad Link Card clears card-linked targets while preserving
                // the wearer's vision/zoom/callout/motion-arm preferences for owned bots.
                next = new BodycamLinkData(
                        false,
                        false,
                        List.of(),
                        0,
                        current.visionMode(),
                        current.zoomLevel(),
                        false,
                        current.calloutsEnabled(),
                        current.motionArmedUuids()
                );
            }
            if (!current.equals(next)) {
                AioMekArmorItem.setBodycamLinkData(suit, next);
                this.suitContainer.setChanged();
                if (this.blockEntity != null && this.blockEntity.getLevel() != null && !this.blockEntity.getLevel().isClientSide()) {
                    this.blockEntity.getLevel().playSound(
                            null,
                            this.blockEntity.getBlockPos(),
                            next.cardInstalled() ? SoundEvents.UI_STONECUTTER_TAKE_RESULT : SoundEvents.ITEM_PICKUP,
                            SoundSource.BLOCKS,
                            0.45F,
                            next.cardInstalled() ? 1.45F : 0.9F
                    );
                }
            }
            return;
        }
        MekSuitUpgrade upgrade = getUpgradeForSlot(moduleIndex);
        if (upgrade == null) {
            return;
        }

        boolean installed = !slotStack.isEmpty() && MekSuitUpgrade.fromStack(slotStack) == upgrade;
        MekSuitUpgradeData current = AioMekArmorItem.getUpgradeData(suit);
        if (current.isInstalled(upgrade) != installed) {
            AioMekArmorItem.setUpgradeData(suit, current.withInstalled(upgrade, installed));
            this.suitContainer.setChanged();
            if (this.blockEntity != null && this.blockEntity.getLevel() != null && !this.blockEntity.getLevel().isClientSide()) {
                this.blockEntity.getLevel().playSound(
                        null,
                        this.blockEntity.getBlockPos(),
                        installed ? SoundEvents.UI_STONECUTTER_TAKE_RESULT : SoundEvents.ITEM_PICKUP,
                        SoundSource.BLOCKS,
                        0.45F,
                        installed ? 1.4F : 0.9F
                );
            }
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return this.suitContainer.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack copied = stack.copy();

        if (index == SLOT_SUIT) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (index == SLOT_TIER) {
            if (!slot.isActive() || !this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (index >= UPGRADE_SLOT_START && index < UPGRADE_SLOT_END) {
            if (!slot.isActive() || !this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Moving from player inventory into workbench
            if (stack.getItem() instanceof AioMekArmorItem
                    || stack.getItem() instanceof AioMekSwordItem
                    || stack.getItem() instanceof MindChipItem) {
                if (!this.moveItemStackTo(stack, SLOT_SUIT, SLOT_SUIT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (isTierUpgradeItem(stack)) {
                Slot tierSlot = this.slots.get(SLOT_TIER);
                if (!tierSlot.isActive() || tierSlot.hasItem() || !tierSlot.mayPlace(stack)) {
                    return ItemStack.EMPTY;
                }
                if (!this.moveItemStackTo(stack, SLOT_TIER, SLOT_TIER + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.getItem() instanceof SwordEnchantModuleCardItem swordCard) {
                if (!isSwordDocked()) {
                    return ItemStack.EMPTY;
                }
                int moduleIndex = SwordEnchantModule.ALL.indexOf(swordCard.getModule());
                if (moduleIndex < 0) {
                    return ItemStack.EMPTY;
                }
                int targetSlotIndex = UPGRADE_SLOT_START + moduleIndex;
                Slot targetSlot = this.slots.get(targetSlotIndex);
                if (!targetSlot.isActive() || !targetSlot.mayPlace(stack)) {
                    return ItemStack.EMPTY;
                }
                if (!this.moveItemStackTo(stack, targetSlotIndex, targetSlotIndex + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.getItem() instanceof SquadLinkCardItem) {
                if (getDockedArmorType() != ArmorType.HELMET) {
                    return ItemStack.EMPTY;
                }
                int targetSlotIndex = UPGRADE_SLOT_START + HELMET_SQUAD_LINK_MODULE_INDEX;
                Slot targetSlot = this.slots.get(targetSlotIndex);
                if (!targetSlot.isActive() || targetSlot.hasItem() || !targetSlot.mayPlace(stack)) {
                    return ItemStack.EMPTY;
                }
                if (!this.moveItemStackTo(stack, targetSlotIndex, targetSlotIndex + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.getItem() instanceof MekSuitUpgradeCardItem cardItem) {
                List<MekSuitUpgrade> allowed = getAllowedUpgradesForDockedSuit();
                MekSuitUpgrade cardUpgrade = cardItem.getUpgrade();
                int moduleIndex = allowed.indexOf(cardUpgrade);
                if (moduleIndex < 0) {
                    return ItemStack.EMPTY;
                }
                int targetSlotIndex = UPGRADE_SLOT_START + moduleIndex;
                Slot targetSlot = this.slots.get(targetSlotIndex);
                if (!targetSlot.isActive() || targetSlot.hasItem() || !targetSlot.mayPlace(stack)) {
                    return ItemStack.EMPTY;
                }
                if (!this.moveItemStackTo(stack, targetSlotIndex, targetSlotIndex + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= PLAYER_INV_START && index < PLAYER_INV_START + 27) {
                if (!this.moveItemStackTo(stack, PLAYER_INV_START + 27, PLAYER_INV_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= PLAYER_INV_START + 27 && index < PLAYER_INV_END) {
                if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_START + 27, false)) {
                    return ItemStack.EMPTY;
                }
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        if (stack.getCount() == copied.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, stack);
        return copied;
    }
}
