package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.entity.AioBlueprintTableBlockEntity;
import com.cosmicchew.terminalmod.entity.RobotBlueprintHelper;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import com.cosmicchew.terminalmod.menu.AioBlueprintTableMenu;
import com.cosmicchew.terminalmod.network.AioBlueprintTableActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AioBlueprintTableScreen extends AbstractContainerScreen<AioBlueprintTableMenu> {
    private int activeTab = 0; // 0 = Built-In Generator, 1 = Duplicator / Editor
    private int selectedType = 0; // 0 = Reactor, 1 = Power Bank, 3 = Space Elevator, 4 = Steam Turbine
    private int selectedSize = 5; // 3..9
    private int scrollOffset = 0;

    private EditBox nameBox;
    private Button typeBtn;
    private Button sizeMinusBtn;
    private Button sizePlusBtn;
    private Button imprintBtn;
    private Button renameBtn;
    private Button copyBtn;

    public AioBlueprintTableScreen(AioBlueprintTableMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 210, 218);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        int x = this.leftPos, y = this.topPos;

        this.addRenderableWidget(Button.builder(Component.literal("Built-In"), b -> {
            this.activeTab = 0;
            this.scrollOffset = 0;
            refreshWidgetState();
        }).bounds(x + 6, y + 18, 96, 14).build());

        this.addRenderableWidget(Button.builder(Component.literal("Duplicate / Edit"), b -> {
            this.activeTab = 1;
            this.scrollOffset = 0;
            refreshWidgetState();
        }).bounds(x + 106, y + 18, 98, 14).build());

        this.typeBtn = Button.builder(Component.literal(getTypeLabel()), b -> {
            this.selectedType = switch (this.selectedType) {
                case 0 -> 1;
                case 1 -> 3;
                case 3 -> 4;
                default -> 0;
            };
            if (this.selectedType == 4 && this.selectedSize < 5) {
                this.selectedSize = 5;
            }
            b.setMessage(Component.literal(getTypeLabel()));
            refreshWidgetState();
        }).bounds(x + 42, y + 38, 160, 14).build();
        this.addRenderableWidget(this.typeBtn);

        this.sizeMinusBtn = Button.builder(Component.literal("-"), b -> {
            int minSize = (this.selectedType == 4) ? 5 : 3;
            this.selectedSize = Math.max(minSize, this.selectedSize - 2);
        }).bounds(x + 42, y + 55, 16, 14).build();
        this.addRenderableWidget(this.sizeMinusBtn);

        this.sizePlusBtn = Button.builder(Component.literal("+"), b -> {
            this.selectedSize = Math.min(9, this.selectedSize + 2);
        }).bounds(x + 186, y + 55, 16, 14).build();
        this.addRenderableWidget(this.sizePlusBtn);

        this.nameBox = new EditBox(this.font, x + 42, y + 72, 160, 14, Component.literal("Name"));
        this.nameBox.setMaxLength(40);
        this.nameBox.setHint(Component.literal("Optional custom name..."));
        this.addRenderableWidget(this.nameBox);

        this.imprintBtn = Button.builder(Component.literal("Imprint Blueprint"), b -> send(
                AioBlueprintTableActionPayload.ACTION_IMPRINT_BUILTIN,
                this.selectedType,
                this.selectedSize,
                this.nameBox.getValue()
        )).bounds(x + 42, y + 90, 160, 15).build();
        this.addRenderableWidget(this.imprintBtn);

        this.renameBtn = Button.builder(Component.literal("Rename"), b -> send(
                AioBlueprintTableActionPayload.ACTION_RENAME_BLUEPRINT,
                0, 0, this.nameBox.getValue()
        )).bounds(x + 156, y + 38, 46, 14).build();
        this.addRenderableWidget(this.renameBtn);

        this.copyBtn = Button.builder(Component.literal("Copy Master -> Target"), b -> send(
                AioBlueprintTableActionPayload.ACTION_COPY_BLUEPRINT,
                0, 0, this.nameBox.getValue()
        )).bounds(x + 42, y + 55, 160, 14).build();
        this.addRenderableWidget(this.copyBtn);

        refreshWidgetState();
    }

    private void refreshWidgetState() {
        boolean tab0 = (this.activeTab == 0);
        this.typeBtn.visible = tab0;
        this.sizeMinusBtn.visible = tab0 && this.selectedType != 3;
        this.sizePlusBtn.visible = tab0 && this.selectedType != 3;
        this.imprintBtn.visible = tab0;

        this.renameBtn.visible = !tab0;
        this.copyBtn.visible = !tab0;

        if (tab0) {
            this.nameBox.setPosition(this.leftPos + 42, this.topPos + 72);
            this.nameBox.setWidth(160);
        } else {
            this.nameBox.setPosition(this.leftPos + 42, this.topPos + 38);
            this.nameBox.setWidth(112);
        }
    }

    private String getTypeLabel() {
        return switch (this.selectedType) {
            case 1 -> "AIO Power Bank";
            case 3 -> "AIO Space Elevator";
            case 4 -> "AIO Steam Turbine";
            default -> "AIO Nuclear Reactor";
        };
    }

    private void send(int action, int arg0, int arg1, String text) {
        ClientPacketDistributor.sendToServer(new AioBlueprintTableActionPayload(
                this.menu.getPos(), action, arg0, arg1, text == null ? "" : text));
    }

    private StructureBlueprintData getInspectedBlueprint() {
        ItemStack master = this.menu.getTableInventory().getItem(AioBlueprintTableBlockEntity.SLOT_MASTER);
        if (!master.isEmpty()) {
            StructureBlueprintData bp = master.get(ModDataComponents.STRUCTURE_BLUEPRINT.get());
            if (bp != null) return bp;
        }
        ItemStack target = this.menu.getTableInventory().getItem(AioBlueprintTableBlockEntity.SLOT_TARGET);
        if (!target.isEmpty()) {
            return target.get(ModDataComponents.STRUCTURE_BLUEPRINT.get());
        }
        return null;
    }

    private List<Map.Entry<Item, Integer>> getShoppingList(StructureBlueprintData bp) {
        if (bp == null) return List.of();
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (var entry : bp.blocks()) {
            if (entry.paletteIndex() < 0 || entry.paletteIndex() >= bp.palette().size()) continue;
            Item item = bp.palette().get(entry.paletteIndex()).getBlock().asItem();
            counts.merge(item, 1, Integer::sum);
        }
        return new ArrayList<>(counts.entrySet());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.activeTab == 1) {
            StructureBlueprintData bp = getInspectedBlueprint();
            int total = getShoppingList(bp).size();
            if (total > 4) {
                this.scrollOffset = Mth.clamp(this.scrollOffset - (scrollY > 0 ? 1 : -1), 0, total - 4);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        // Slot labels
        graphics.text(this.font, "Src", x + 13, y + 33, 0xFF94A3B8, false);
        graphics.text(this.font, "Out", x + 13, y + 63, 0xFF00E5FF, false);

        if (this.activeTab == 0) {
            String sizeStr = this.selectedType == 3
                    ? "11x9x11 (Fixed)"
                    : (this.selectedSize + "x" + this.selectedSize + "x" + this.selectedSize);
            graphics.centeredText(this.font, sizeStr, x + 122, y + 58, 0xFF7DD3FC);

            StructureBlueprintData preview = RobotBlueprintHelper.buildBuiltinBlueprint(this.selectedType, this.selectedSize);
            graphics.text(this.font, "Blocks: " + preview.blocks().size() + " | Insert AIO Blueprint in Out",
                    x + 42, y + 111, 0xFF94A3B8, false);
        } else {
            // Shopping list panel
            int lx = x + 42, ly = y + 73, lw = 160, lh = 56;
            graphics.fill(lx, ly, lx + lw, ly + lh, 0xFF0C1018);
            drawOutline(graphics, lx, ly, lw, lh, 0xFF2A3548);
            StructureBlueprintData bp = getInspectedBlueprint();
            if (bp == null) {
                graphics.centeredText(this.font, "Insert Blueprint to inspect", lx + lw / 2, ly + 24, 0xFF64748B);
            } else {
                graphics.text(this.font, bp.name() + " (" + bp.blocks().size() + ")", lx + 4, ly + 3, 0xFF00E5FF, false);
                List<Map.Entry<Item, Integer>> list = getShoppingList(bp);
                int maxRows = 4;
                for (int i = 0; i < maxRows && (i + this.scrollOffset) < list.size(); i++) {
                    var e = list.get(i + this.scrollOffset);
                    String itemName = e.getKey().getName(new ItemStack(e.getKey())).getString();
                    if (itemName.length() > 19) itemName = itemName.substring(0, 18) + ".";
                    int ry = ly + 14 + i * 10;
                    graphics.text(this.font, itemName, lx + 4, ry, 0xFFE2E8F0, false);
                    String qty = "x" + e.getValue();
                    graphics.text(this.font, qty, lx + lw - 4 - this.font.width(qty), ry, 0xFF38BDF8, false);
                }
            }
        }

        for (Slot s : this.menu.slots) {
            int sx = x + s.x - 1, sy = y + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF0E121A);
            drawOutline(graphics, sx, sy, 18, 18, 0xFF2A3548);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 8, 6, 0xFF00E5FF, false);
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }
}
