package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.PipeUpgradeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;

public class UniversalCableMenu extends AbstractContainerMenu {
    private final BlockPos cablePos;
    private final Direction face;
    private final UniversalCableBlockEntity cableBe;
    private final ContainerData dataAccess;
    private final SimpleContainer filterContainer;
    private final SimpleContainer upgradeContainer;
    private Fluid storedFluid = Fluids.EMPTY;

    // Client-side constructor
    public UniversalCableMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        super(ModMenuTypes.UNIVERSAL_CABLE_MENU.get(), containerId);
        ProblemReporter reporter = ProblemReporter.DISCARDING;
        ValueInput in = TagValueInput.create(reporter, playerInventory.player.level().registryAccess(), initialData);
        this.cablePos = BlockPos.of(in.getLongOr("CablePos", 0L));
        int faceIdx = in.getIntOr("Face", Direction.NORTH.get3DDataValue());
        this.face = (faceIdx >= 0 && faceIdx < 6) ? Direction.from3DDataValue(faceIdx) : Direction.NORTH;
        this.cableBe = null;
        this.dataAccess = new SimpleContainerData(15);

        this.dataAccess.set(6, in.getBooleanOr("ItemChannel", true) ? 1 : 0);
        this.dataAccess.set(7, in.getBooleanOr("FluidChannel", true) ? 1 : 0);
        this.dataAccess.set(8, in.getBooleanOr("EnergyChannel", true) ? 1 : 0);
        this.dataAccess.set(9, in.getBooleanOr("Blacklist", false) ? 1 : 0);
        this.dataAccess.set(12, in.getBooleanOr("MatchNbt", false) ? 1 : 0);
        this.dataAccess.set(13, in.getBooleanOr("MatchTag", false) ? 1 : 0);
        this.dataAccess.set(14, in.getBooleanOr("RoundRobin", false) ? 1 : 0);
        for (int i = 0; i < 6; i++) {
            this.dataAccess.set(i, in.getIntOr("SideMode_" + i, 0));
        }
        int energy = in.getIntOr("StoredEnergy", 0);
        this.dataAccess.set(10, energy & 0xFFFF);
        this.dataAccess.set(11, (energy >> 16) & 0xFFFF);

        String fId = in.getStringOr("StoredFluid", "");
        if (!fId.isEmpty()) {
            Identifier parsed = Identifier.tryParse(fId);
            this.storedFluid = parsed != null
                    ? BuiltInRegistries.FLUID.get(parsed).map(net.minecraft.core.Holder::value).orElse(Fluids.EMPTY)
                    : Fluids.EMPTY;
        }

        this.filterContainer = new SimpleContainer(9);
        this.upgradeContainer = new SimpleContainer(2);
        NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in.childOrEmpty("Filters"), list);
        for (int i = 0; i < 9; i++) {
            this.filterContainer.setItem(i, list.get(i));
        }

        NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in.childOrEmpty("Upgrades"), upgList);
        for (int i = 0; i < 2; i++) {
            this.upgradeContainer.setItem(i, upgList.get(i));
        }

        this.addDataSlots(this.dataAccess);
        buildSlots(playerInventory);
    }

    // Server-side constructor (bound strictly to a specific face)
    public UniversalCableMenu(int containerId, Inventory playerInventory, UniversalCableBlockEntity cableBe, Direction face) {
        super(ModMenuTypes.UNIVERSAL_CABLE_MENU.get(), containerId);
        this.cablePos = cableBe.getBlockPos();
        this.face = face != null ? face : Direction.NORTH;
        this.cableBe = cableBe;
        this.dataAccess = cableBe.createFaceDataAccess(this.face);
        UniversalCableBlockEntity.FaceConfig cfg = cableBe.getFaceConfig(this.face);
        this.filterContainer = cfg.getFilterContainer();
        this.upgradeContainer = cfg.getUpgradeContainer();
        this.storedFluid = cableBe.getStoredFluid();

        this.addDataSlots(this.dataAccess);
        buildSlots(playerInventory);
    }

    private void buildSlots(Inventory playerInventory) {
        // 9 Filter Ghost Slots at y: 67
        for (int i = 0; i < 9; i++) {
            this.addSlot(new Slot(this.filterContainer, i, 8 + i * 18, 67) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return true;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }

        // 2 Dedicated Upgrade Slots at y: 89 (x: 134, 152)
        this.addSlot(new Slot(this.upgradeContainer, 0, 134, 89) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof PipeUpgradeItem;
            }
        });
        this.addSlot(new Slot(this.upgradeContainer, 1, 152, 89) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof PipeUpgradeItem;
            }
        });

        // Player Inventory at y: 114
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 114 + row * 18));
            }
        }

        // Hotbar at y: 172
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 172));
        }
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (slotId >= 0 && slotId < 9) {
            ItemStack cursorStack = getCarried();
            if (!cursorStack.isEmpty()) {
                filterContainer.setItem(slotId, cursorStack.copyWithCount(1));
            } else {
                filterContainer.setItem(slotId, ItemStack.EMPTY);
            }
            if (cableBe != null) {
                cableBe.setChanged();
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack slotStack = slot.getItem();
        ItemStack copy = slotStack.copy();

        if (index >= 9 && index <= 10) {
            if (!this.moveItemStackTo(slotStack, 11, 47, true)) {
                return ItemStack.EMPTY;
            }
        } else if (index >= 11) {
            if (slotStack.getItem() instanceof PipeUpgradeItem) {
                if (!this.moveItemStackTo(slotStack, 9, 11, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                for (int i = 0; i < 9; i++) {
                    if (filterContainer.getItem(i).isEmpty()) {
                        filterContainer.setItem(i, slotStack.copyWithCount(1));
                        if (cableBe != null) cableBe.setChanged();
                        return ItemStack.EMPTY;
                    }
                }
                return ItemStack.EMPTY;
            }
        }

        if (slotStack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(cablePos.getX() + 0.5, cablePos.getY() + 0.5, cablePos.getZ() + 0.5) <= 64.0;
    }

    public BlockPos getCablePos() {
        return cablePos;
    }

    public Direction getFace() {
        return face;
    }

    public CableSideMode getSideMode(int sideIndex) {
        int ord = dataAccess.get(sideIndex);
        if (ord >= 0 && ord < CableSideMode.values().length) {
            return CableSideMode.values()[ord];
        }
        return CableSideMode.NORMAL;
    }

    public boolean isItemChannelEnabled() {
        return dataAccess.get(6) != 0;
    }

    public boolean isFluidChannelEnabled() {
        return dataAccess.get(7) != 0;
    }

    public boolean isEnergyChannelEnabled() {
        return dataAccess.get(8) != 0;
    }

    public boolean isBlacklist() {
        return dataAccess.get(9) != 0;
    }

    public boolean isMatchNbt() {
        return dataAccess.get(12) != 0;
    }

    public boolean isMatchTag() {
        return dataAccess.get(13) != 0;
    }

    public boolean isRoundRobin() {
        return dataAccess.get(14) != 0;
    }

    public int getStoredEnergy() {
        int low = dataAccess.get(10);
        int high = dataAccess.get(11);
        return (high << 16) | (low & 0xFFFF);
    }

    public Fluid getStoredFluid() {
        return storedFluid;
    }

    public SimpleContainer getFilterContainer() {
        return filterContainer;
    }

    public SimpleContainer getUpgradeContainer() {
        return upgradeContainer;
    }
}
