package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.item.AioBlueprintItem;
import com.cosmicchew.terminalmod.item.AioBlueprintScannerItem;
import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import com.cosmicchew.terminalmod.menu.AioBlueprintTableMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

public class AioBlueprintTableBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_MASTER = 0;
    public static final int SLOT_TARGET = 1;

    private final SimpleContainer inventory = new SimpleContainer(2) {
        @Override
        public boolean canPlaceItem(int index, ItemStack stack) {
            if (index == SLOT_MASTER) return AioBlueprintItem.isBlueprintSource(stack);
            if (index == SLOT_TARGET) return stack.getItem() instanceof AioBlueprintItem;
            return false;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            AioBlueprintTableBlockEntity.this.setChanged();
        }
    };

    public AioBlueprintTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIO_BLUEPRINT_TABLE_BE.get(), pos, state);
    }

    public SimpleContainer getInventory() {
        return inventory;
    }

    @Nullable
    public StructureBlueprintData getMasterBlueprint() {
        ItemStack master = inventory.getItem(SLOT_MASTER);
        if (master.isEmpty()) return null;
        return master.get(ModDataComponents.STRUCTURE_BLUEPRINT.get());
    }

    public boolean imprintOntoTarget(Player player, StructureBlueprintData data) {
        if (data == null) return false;
        ItemStack target = inventory.getItem(SLOT_TARGET);
        if (target.isEmpty() || !(target.getItem() instanceof AioBlueprintItem)) {
            return false;
        }
        if (target.getCount() == 1) {
            AioBlueprintItem.setBlueprint(target, data);
        } else {
            target.shrink(1);
            ItemStack copy = new ItemStack(target.getItem(), 1);
            AioBlueprintItem.setBlueprint(copy, data);
            if (!player.getInventory().add(copy)) {
                player.drop(copy, false);
            }
        }
        inventory.setChanged();
        return true;
    }

    public boolean renameBlueprint(String newName) {
        if (newName == null || newName.isBlank()) return false;
        ItemStack master = inventory.getItem(SLOT_MASTER);
        if (!master.isEmpty() && (master.getItem() instanceof AioBlueprintItem || master.getItem() instanceof AioBlueprintScannerItem)) {
            StructureBlueprintData bp = master.get(ModDataComponents.STRUCTURE_BLUEPRINT.get());
            if (bp != null) {
                master.set(ModDataComponents.STRUCTURE_BLUEPRINT.get(), bp.withName(newName));
                inventory.setChanged();
                return true;
            }
        }
        ItemStack target = inventory.getItem(SLOT_TARGET);
        if (!target.isEmpty() && target.getItem() instanceof AioBlueprintItem) {
            StructureBlueprintData bp = target.get(ModDataComponents.STRUCTURE_BLUEPRINT.get());
            if (bp != null) {
                target.set(ModDataComponents.STRUCTURE_BLUEPRINT.get(), bp.withName(newName));
                inventory.setChanged();
                return true;
            }
        }
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.aio_blueprint_table");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new AioBlueprintTableMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, inventory.getItems());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ContainerHelper.loadAllItems(input, inventory.getItems());
    }
}
