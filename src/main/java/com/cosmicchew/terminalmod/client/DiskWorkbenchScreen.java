package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.item.DriveTier;
import com.cosmicchew.terminalmod.item.FluidDiskDriveItem;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.menu.DiskWorkbenchMenu;
import com.cosmicchew.terminalmod.network.DiskWorkbenchActionPayload;
import com.cosmicchew.terminalmod.storage.StoredItemStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class DiskWorkbenchScreen extends AbstractContainerScreen<DiskWorkbenchMenu> {
    // Header navigation tab dimensions (spanning exactly [leftPos + 8, leftPos + imageWidth - 8])
    private static final int TAB_W = 76;
    private static final int TAB_GAP = 6;
    private static final int TAB_START_X = 8;

    private EditBox ruleInput;
    private int selectedPurgeIndex = -1;
    private int purgeScrollOffset = 0;
    private int rulesScrollOffset = 0;
    private long inputErrorUntil = 0;
    private String inputErrorMessage = "";

    public DiskWorkbenchScreen(DiskWorkbenchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, DiskWorkbenchMenu.IMAGE_WIDTH, DiskWorkbenchMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;

        // Band 2: Input EditBox strictly positioned with 8px left margin and 6px gap to Add button
        this.ruleInput = new EditBox(this.font, this.leftPos + 8, this.topPos + 56, 194, 16, Component.literal("Rule Input"));
        this.ruleInput.setMaxLength(50);
        this.ruleInput.setHint(Component.literal("item_id, #tag, or @modid").withStyle(ChatFormatting.DARK_GRAY));
        this.ruleInput.setEditable(this.menu.getActiveTab() == 1);
        this.ruleInput.setCanLoseFocus(true);
        this.ruleInput.visible = (this.menu.getActiveTab() == 1);
        this.addRenderableWidget(this.ruleInput);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;
        int w = this.imageWidth;
        int h = this.imageHeight;

        // 1. Tech Chassis Outer Frame & Background
        drawMainChassis(graphics, x, y, w, h);

        // 2. Header Tabs
        drawHeaderTabs(graphics, x, y, mouseX, mouseY);

        // Groove Divider below tabs
        drawGroove(graphics, x + 6, y + 20, w - 12);

        // 3. Tab Contents
        int activeTab = this.menu.getActiveTab();
        if (activeTab == 0) {
            renderTabTransfer(graphics, x, y, mouseX, mouseY);
        } else if (activeTab == 1) {
            renderTabPartition(graphics, x, y, mouseX, mouseY, partialTick);
        } else if (activeTab == 2) {
            renderTabPurge(graphics, x, y, mouseX, mouseY);
        }

        // Groove Divider above player inventory
        drawGroove(graphics, x + 6, y + 150, w - 12);

        // 4. Player Inventory & Hotbar (using single-sourced centered coordinates)
        int invX = x + DiskWorkbenchMenu.INV_X;
        int invY = y + DiskWorkbenchMenu.INV_Y;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                drawTechSlot(graphics, invX + c * 18, invY + r * 18);
            }
        }
        int hotbarY = y + DiskWorkbenchMenu.HOTBAR_Y;
        graphics.fill(invX, hotbarY - 3, invX + 162, hotbarY - 2, 0xFF3A4450);
        for (int c = 0; c < 9; c++) {
            drawTechSlot(graphics, invX + c * 18, hotbarY);
        }
    }

    private void drawHeaderTabs(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
        int activeTab = this.menu.getActiveTab();
        String[] tabNames = new String[]{"Transfer", "Partition", "Purge"};

        for (int i = 0; i < 3; i++) {
            int curX = x + TAB_START_X + i * (TAB_W + TAB_GAP);
            boolean selected = (i == activeTab);
            boolean hover = insideRect(mouseX, mouseY, curX, y + 5, TAB_W, 14);

            int bg = selected ? 0xFF2A3644 : (hover ? 0xFF222C36 : 0xFF182028);
            int border = selected ? 0xFF00E5FF : (hover ? 0xFF5A6674 : 0xFF3A4450);
            int textCol = selected ? 0xFF00E5FF : (hover ? 0xFFFFFFFF : 0xFF8899A6);

            graphics.fill(curX, y + 5, curX + TAB_W, y + 19, bg);
            drawBoxOutline(graphics, curX, y + 5, TAB_W, 14, border);
            drawFlatCenteredText(graphics, tabNames[i], curX + TAB_W / 2, y + 8, textCol);
        }
    }

    // --- Tab 0: Transfer ---
    private void renderTabTransfer(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
        int slot0X = x + DiskWorkbenchMenu.TRANSFER_SOURCE_SLOT_X;
        int slot0Y = y + DiskWorkbenchMenu.TRANSFER_SOURCE_SLOT_Y;
        int slot1X = x + DiskWorkbenchMenu.TRANSFER_TARGET_SLOT_X;
        int slot1Y = y + DiskWorkbenchMenu.TRANSFER_TARGET_SLOT_Y;

        // Slot 0 (Source Drive) - 18x18 frame rendered at (slotX - 1, slotY - 1)
        drawTechSlot(graphics, slot0X, slot0Y);
        drawFlatCenteredText(graphics, "Source Drive", slot0X + 8, y + 21, 0xFF8899A6);

        ItemStack srcStack = this.menu.getSlot(0).getItem();
        if (!srcStack.isEmpty()) {
            String srcLabel = getDriveSummary(srcStack);
            drawFlatCenteredText(graphics, srcLabel, slot0X + 8, slot0Y + 22, 0xFF00D2D3);
        } else {
            drawFlatCenteredText(graphics, "Empty", slot0X + 8, slot0Y + 22, 0xFF5A6674);
        }

        // Center Arrow
        drawFlatCenteredText(graphics, "->", x + 128, y + 44, 0xFF00E5FF);

        // Slot 1 (Target Drive) - 18x18 frame rendered at (slotX - 1, slotY - 1)
        drawTechSlot(graphics, slot1X, slot1Y);
        drawFlatCenteredText(graphics, "Target Drive", slot1X + 8, y + 21, 0xFF8899A6);

        ItemStack tgtStack = this.menu.getSlot(1).getItem();
        if (!tgtStack.isEmpty()) {
            String tgtLabel = getDriveSummary(tgtStack);
            drawFlatCenteredText(graphics, tgtLabel, slot1X + 8, slot1Y + 22, 0xFF00E5FF);
        } else {
            drawFlatCenteredText(graphics, "Empty", slot1X + 8, slot1Y + 22, 0xFF5A6674);
        }

        // Transfer All Button (centered between slots at x = 73, y = 84, w = 110, h = 18)
        int btnW = 110;
        int btnH = 18;
        int btnX = x + 73;
        int btnY = y + 84;
        boolean canTransfer = !srcStack.isEmpty() && !tgtStack.isEmpty();
        boolean hover = insideRect(mouseX, mouseY, btnX, btnY, btnW, btnH);

        int bg = !canTransfer ? 0xFF1E242C : (hover ? 0xFF1A3A3A : 0xFF142C2C);
        int border = !canTransfer ? 0xFF3A4450 : (hover ? 0xFF00E5FF : 0xFF00A8A8);
        int textCol = !canTransfer ? 0xFF5A6674 : (hover ? 0xFFFFFFFF : 0xFF00E5FF);

        graphics.fill(btnX, btnY, btnX + btnW, btnY + btnH, bg);
        drawBoxOutline(graphics, btnX, btnY, btnW, btnH, border);
        drawFlatCenteredText(graphics, "Transfer All", btnX + btnW / 2, btnY + 5, textCol);

        // Explanation text (wrapped with safe margins)
        int maxWidth = 210;
        List<FormattedCharSequence> lines = this.font.split(Component.literal("Upgrades drive tier & merges stored items up to capacity"), maxWidth);
        int lineY = y + 110;
        for (FormattedCharSequence line : lines) {
            int lineWidth = this.font.width(line);
            graphics.text(this.font, line, (x + 128) - (lineWidth / 2), lineY, 0xFF687482, false);
            lineY += 9;
        }
    }

    // --- Tab 1: Partition & Tag Block ---
    private void renderTabPartition(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTick) {
        int slot0X = x + DiskWorkbenchMenu.PARTITION_DRIVE_SLOT_X;
        int slot0Y = y + DiskWorkbenchMenu.PARTITION_DRIVE_SLOT_Y;

        // Band 1 (Top): Left = Drive slot at (18, 32); Right = Mode toggle and Block NBT toggle side by side
        drawTechSlot(graphics, slot0X, slot0Y);
        drawFlatCenteredText(graphics, "Drive", slot0X + 8, y + 21, 0xFF8899A6);

        ItemStack active = this.menu.getSlot(0).getItem();
        boolean hasDrive = !active.isEmpty() && active.getItem() instanceof ItemDiskDriveItem;

        // Top Controls: Mode button (w: 96) and Block NBT button (w: 96) side by side with 8px margin
        int modeBtnX = x + 48;
        int modeBtnY = y + 32;
        int modeBtnW = 96;
        int modeBtnH = 18;
        boolean modeHover = insideRect(mouseX, mouseY, modeBtnX, modeBtnY, modeBtnW, modeBtnH);

        ItemDiskDriveItem.FilterMode mode = hasDrive ? ItemDiskDriveItem.getFilterMode(active) : ItemDiskDriveItem.FilterMode.NONE;
        int modeBg = switch (mode) {
            case WHITELIST -> 0xFF3A2E14;
            case BLACKLIST -> 0xFF3A1818;
            case NONE -> 0xFF1E242C;
        };
        int modeBorder = switch (mode) {
            case WHITELIST -> (modeHover ? 0xFFFFD700 : 0xFFD4AC0D);
            case BLACKLIST -> (modeHover ? 0xFFFF3333 : 0xFFC0392B);
            case NONE -> (modeHover ? 0xFF8899A6 : 0xFF3A4450);
        };
        int modeTextCol = switch (mode) {
            case WHITELIST -> 0xFFFFD700;
            case BLACKLIST -> 0xFFFF5555;
            case NONE -> 0xFF8899A6;
        };
        String modeText = switch (mode) {
            case WHITELIST -> "Mode: WHITELIST";
            case BLACKLIST -> "Mode: BLACKLIST";
            case NONE -> "Mode: OFF";
        };

        graphics.fill(modeBtnX, modeBtnY, modeBtnX + modeBtnW, modeBtnY + modeBtnH, modeBg);
        drawBoxOutline(graphics, modeBtnX, modeBtnY, modeBtnW, modeBtnH, modeBorder);
        drawFlatCenteredText(graphics, modeText, modeBtnX + modeBtnW / 2, modeBtnY + 5, modeTextCol);

        // Block NBT-Heavy Toggle Button
        boolean blockNbt = hasDrive && ItemDiskDriveItem.isBlockUnstackableNbt(active);
        int nbtBtnX = x + 152;
        int nbtBtnY = y + 32;
        int nbtBtnW = 96;
        int nbtBtnH = 18;
        boolean nbtHover = insideRect(mouseX, mouseY, nbtBtnX, nbtBtnY, nbtBtnW, nbtBtnH);

        int nbtBg = blockNbt ? 0xFF1E3A2C : 0xFF1E242C;
        int nbtBorder = blockNbt ? (nbtHover ? 0xFF3CDD81 : 0xFF2ECC71) : (nbtHover ? 0xFF5A6674 : 0xFF3A4450);
        int nbtTextCol = blockNbt ? (nbtHover ? 0xFFFFFFFF : 0xFF2ECC71) : (nbtHover ? 0xFFD0D7DE : 0xFF8899A6);
        String nbtText = blockNbt ? "NBT-Lock: ON" : "NBT-Lock: OFF";

        graphics.fill(nbtBtnX, nbtBtnY, nbtBtnX + nbtBtnW, nbtBtnY + nbtBtnH, nbtBg);
        drawBoxOutline(graphics, nbtBtnX, nbtBtnY, nbtBtnW, nbtBtnH, nbtBorder);
        drawFlatCenteredText(graphics, nbtText, nbtBtnX + nbtBtnW / 2, nbtBtnY + 5, nbtTextCol);

        // Band 2 (Input): EditBox (leftPos + 8, w: 194) + [+ Add] Button (leftPos + 208, w: 40)
        // EditBox is rendered automatically by the Minecraft widget system
        long now = System.currentTimeMillis();
        boolean hasInputError = now < this.inputErrorUntil;
        if (hasInputError) {
            drawBoxOutline(graphics, this.ruleInput.getX() - 1, this.ruleInput.getY() - 1, this.ruleInput.getWidth() + 2, this.ruleInput.getHeight() + 2, 0xFFFF3333);
            drawBoxOutline(graphics, this.ruleInput.getX(), this.ruleInput.getY(), this.ruleInput.getWidth(), this.ruleInput.getHeight(), 0xFFFF5555);
            if (insideRect(mouseX, mouseY, this.ruleInput.getX() - 2, this.ruleInput.getY() - 4, this.ruleInput.getWidth() + 48, this.ruleInput.getHeight() + 8)) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("⚠ " + this.inputErrorMessage).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                ), mouseX, mouseY);
            }
        }

        int addBtnX = x + 208;
        int addBtnY = y + 56;
        int addBtnW = 40;
        int addBtnH = 16;
        boolean addHover = insideRect(mouseX, mouseY, addBtnX, addBtnY, addBtnW, addBtnH);
        graphics.fill(addBtnX, addBtnY, addBtnX + addBtnW, addBtnY + addBtnH, addHover ? 0xFF1E3A2C : 0xFF14281E);
        drawBoxOutline(graphics, addBtnX, addBtnY, addBtnW, addBtnH, addHover ? 0xFF2ECC71 : 0xFF1E824C);
        drawFlatCenteredText(graphics, "+ Add", addBtnX + addBtnW / 2, addBtnY + 4, addHover ? 0xFFFFFFFF : 0xFF2ECC71);

        // Band 3 (Presets): 2 compact rows wrapped strictly inside [leftPos + 8, leftPos + 248]
        String[] presetNames = new String[]{"#ores", "#ingots", "#gems", "#raw", "#tools", "#armor", "#foods", "#enchant"};
        String[] presetTags = new String[]{"#c:ores", "#c:ingots", "#c:gems", "#c:raw_materials", "#c:tools", "#c:armor", "#c:foods", "#c:enchantables"};
        int[] btnWidths = new int[]{55, 55, 55, 57, 55, 55, 55, 57};
        int[] btnXOffsets = new int[]{8, 69, 130, 191, 8, 69, 130, 191};
        int[] btnYOffsets = new int[]{76, 76, 76, 76, 91, 91, 91, 91};

        List<String> currentTags = hasDrive ? ItemDiskDriveItem.getTagFilters(active) : List.of();

        for (int i = 0; i < presetNames.length; i++) {
            String pTag = presetTags[i];
            boolean isPresetActive = currentTags.contains(pTag) || currentTags.contains(pTag.substring(1))
                    || (pTag.equals("#c:foods") && (currentTags.contains("#c:food") || currentTags.contains("c:food")));
            int bx = x + btnXOffsets[i];
            int by = y + btnYOffsets[i];
            int bw = btnWidths[i];
            int bh = 12;
            boolean pHover = insideRect(mouseX, mouseY, bx, by, bw, bh);

            int pBg = isPresetActive ? 0xFF1E3A2C : 0xFF1E242C;
            int pBord = isPresetActive ? 0xFF2ECC71 : (pHover ? 0xFF5A6674 : 0xFF3A4450);
            int pText = isPresetActive ? 0xFF2ECC71 : (pHover ? 0xFFFFFFFF : 0xFF8899A6);

            graphics.fill(bx, by, bx + bw, by + bh, pBg);
            drawBoxOutline(graphics, bx, by, bw, bh, pBord);
            drawFlatCenteredText(graphics, presetNames[i], bx + bw / 2, by + 2, pText);
        }

        // Band 4 (Rules List & Action): Scrollable active rules list (x + 8 to x + 248, w: 240, h: 26)
        int listX = x + 8;
        int listY = y + 106;
        int listW = 240;
        int listH = 26;
        graphics.fill(listX, listY, listX + listW, listY + listH, 0xFF141A22);
        drawBoxOutline(graphics, listX, listY, listW, listH, 0xFF2A3644);

        List<String> allRules = new ArrayList<>();
        if (hasDrive) {
            for (String t : ItemDiskDriveItem.getTagFilters(active)) {
                if (t.startsWith("#")) {
                    allRules.add(t);
                } else {
                    Identifier id = Identifier.tryParse(t);
                    if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                        allRules.add(t);
                    } else {
                        allRules.add("#" + t);
                    }
                }
            }
            for (String m : ItemDiskDriveItem.getModFilters(active)) {
                allRules.add(m.startsWith("@") ? m : "@" + m);
            }
        }

        String hoveredRuleTooltip = null;

        if (allRules.isEmpty()) {
            drawFlatCenteredText(graphics, hasDrive ? "No active partition rules" : "Insert drive to configure filters", listX + listW / 2, listY + 9, 0xFF5A6674);
        } else {
            int visibleRows = 2;
            int rowH = 12;
            int maxScroll = Math.max(0, allRules.size() - visibleRows);
            rulesScrollOffset = Mth.clamp(rulesScrollOffset, 0, maxScroll);
            boolean hasScrollbar = allRules.size() > visibleRows;
            int rx = hasScrollbar ? (listX + listW - 19) : (listX + listW - 14);
            int maxTextWidth = rx - (listX + 6);

            // Scissor clipping bound strictly to inner box: [listX, listY, listX + listW, listY + listH]
            graphics.enableScissor(listX, listY, listX + listW, listY + listH);

            for (int i = 0; i < visibleRows && (rulesScrollOffset + i) < allRules.size(); i++) {
                int ruleIndex = rulesScrollOffset + i;
                String r = allRules.get(ruleIndex);
                int ry = listY + 1 + i * rowH;

                boolean rowHover = insideRect(mouseX, mouseY, listX + 2, ry, rx - listX - 2, rowH);
                if (rowHover) {
                    graphics.fill(listX + 2, ry, rx + 12, ry + rowH, 0xFF1C2430);
                    hoveredRuleTooltip = r;
                }

                // Truncate if wider than maxTextWidth
                String displayText = r;
                if (this.font.width(displayText) > maxTextWidth) {
                    displayText = this.font.plainSubstrByWidth(displayText, maxTextWidth - this.font.width("...")) + "...";
                }

                int textColor = r.startsWith("#") ? 0xFF00E5FF : (r.startsWith("@") ? 0xFFFFD700 : 0xFF2ECC71);
                drawFlatText(graphics, displayText, listX + 4, ry + 2, textColor);

                // Small [x] remove button
                boolean xHover = insideRect(mouseX, mouseY, rx - 1, ry, 12, 10);
                if (xHover) {
                    graphics.fill(rx - 1, ry, rx + 11, ry + 10, 0xFF3A1818);
                    drawBoxOutline(graphics, rx - 1, ry, 12, 10, 0xFFFF3333);
                }
                drawFlatCenteredText(graphics, "x", rx + 5, ry + 1, xHover ? 0xFFFF3333 : 0xFF885555);
            }

            // Draw scrollbar if more rules than visible
            if (hasScrollbar) {
                int trackX = listX + listW - 5;
                int trackY = listY + 2;
                int trackH = listH - 4;
                graphics.fill(trackX, trackY, trackX + 3, trackY + trackH, 0xFF1E2832);

                int thumbH = Math.max(4, trackH * visibleRows / allRules.size());
                int thumbY = trackY + (int) ((trackH - thumbH) * ((double) rulesScrollOffset / maxScroll));
                graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFF00E5FF);
            }

            graphics.disableScissor();
        }

        // [Copy from Disk Contents] Button (x + 38, y + 134, w: 180, h: 13)
        int copyBtnX = x + 38;
        int copyBtnY = y + 134;
        int copyBtnW = 180;
        int copyBtnH = 13;
        boolean copyHover = insideRect(mouseX, mouseY, copyBtnX, copyBtnY, copyBtnW, copyBtnH);

        graphics.fill(copyBtnX, copyBtnY, copyBtnX + copyBtnW, copyBtnY + copyBtnH, copyHover ? 0xFF223644 : 0xFF1A2834);
        drawBoxOutline(graphics, copyBtnX, copyBtnY, copyBtnW, copyBtnH, copyHover ? 0xFF00E5FF : 0xFF3A5060);
        drawFlatCenteredText(graphics, "Copy from Disk Contents", copyBtnX + copyBtnW / 2, copyBtnY + 3, copyHover ? 0xFF00E5FF : 0xFF88BBDD);

        // Tooltips for Tab 1
        if (hoveredRuleTooltip != null) {
            String kind = hoveredRuleTooltip.startsWith("#") ? "Item Tag Filter" : (hoveredRuleTooltip.startsWith("@") ? "Mod Filter" : "Item ID Filter");
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(hoveredRuleTooltip).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal(kind).withStyle(ChatFormatting.GRAY),
                    Component.literal("Click x to remove rule").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (modeHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Filter Mode").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD),
                    Component.literal(switch (mode) {
                        case WHITELIST -> "WHITELIST: Only items matching partition rules can enter the disk.";
                        case BLACKLIST -> "BLACKLIST: Items matching partition rules are blocked from the disk.";
                        case NONE -> "OFF: Filtering is disabled; all valid items are accepted.";
                    }).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (nbtHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Block NBT-Heavy & Unstackables").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                    Component.literal("When enabled, blocks tools, weapons, armor, and items with custom data to keep the disk lean.").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (copyHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Copy from Disk Contents").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                    Component.literal("Scans items currently stored on the disk and generates whitelist rules for them.").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else {
            for (int i = 0; i < presetNames.length; i++) {
                int bx = x + btnXOffsets[i];
                int by = y + btnYOffsets[i];
                int bw = btnWidths[i];
                int bh = 12;
                if (insideRect(mouseX, mouseY, bx, by, bw, bh)) {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.literal("Preset: " + presetNames[i]).withStyle(ChatFormatting.YELLOW).withStyle(ChatFormatting.BOLD),
                            Component.literal("Tag: " + presetTags[i]).withStyle(ChatFormatting.DARK_GRAY),
                            Component.literal("Click to toggle this filter rule on the active disk.").withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                    break;
                }
            }
        }
    }

    // --- Tab 2: Purge Tool ---
    private void renderTabPurge(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
        int slot0X = x + DiskWorkbenchMenu.PURGE_DRIVE_SLOT_X;
        int slot0Y = y + DiskWorkbenchMenu.PURGE_DRIVE_SLOT_Y;

        // Drive Slot at (18, 32)
        drawTechSlot(graphics, slot0X, slot0Y);
        drawFlatCenteredText(graphics, "Drive", slot0X + 8, y + 21, 0xFF8899A6);

        ItemStack active = this.menu.getSlot(0).getItem();
        boolean hasDrive = !active.isEmpty() && active.getItem() instanceof ItemDiskDriveItem;

        var registries = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.registryAccess() : null;
        List<StoredItemStack> stored = (hasDrive && registries != null) ? ItemDiskDriveItem.loadItems(registries, active) : List.of();

        if (!hasDrive) {
            drawFlatCenteredText(graphics, "Empty", slot0X + 8, slot0Y + 22, 0xFF5A6674);
        }

        // Distinct Stored Items List (x + 48, y + 34, w: 200, h: 68)
        int listX = x + 48;
        int listY = y + 34;
        int listW = 200;
        int listH = 68;
        String headerText = hasDrive ? (getDriveSummary(active) + " - " + stored.size() + " types") : ("Stored Items (" + stored.size() + " types)");
        drawFlatText(graphics, headerText, listX, y + 24, 0xFF8899A6);
        graphics.fill(listX, listY, listX + listW, listY + listH, 0xFF141A22);
        drawBoxOutline(graphics, listX, listY, listW, listH, 0xFF2A3644);

        StoredItemStack hoveredItemEntry = null;

        if (stored.isEmpty()) {
            drawFlatCenteredText(graphics, hasDrive ? "No items stored on drive" : "Insert drive to purge items", listX + listW / 2, listY + 30, 0xFF5A6674);
        } else {
            int visibleRows = 3;
            int rowH = 22;
            int maxScroll = Math.max(0, stored.size() - visibleRows);
            purgeScrollOffset = Mth.clamp(purgeScrollOffset, 0, maxScroll);
            boolean hasScrollbar = stored.size() > visibleRows;
            int itemRowW = hasScrollbar ? (listW - 10) : (listW - 4);

            for (int i = 0; i < visibleRows && (purgeScrollOffset + i) < stored.size(); i++) {
                int index = purgeScrollOffset + i;
                StoredItemStack entry = stored.get(index);
                int ry = listY + 1 + i * rowH;
                boolean isSelected = (index == selectedPurgeIndex);
                boolean isHover = insideRect(mouseX, mouseY, listX + 2, ry, itemRowW, rowH - 1);
                if (isHover) {
                    hoveredItemEntry = entry;
                }

                int rowBg = isSelected ? 0xFF2A3644 : (isHover ? 0xFF1E2832 : 0xFF182028);
                int rowBorder = isSelected ? 0xFF00E5FF : (isHover ? 0xFF3A5060 : 0xFF222C36);
                graphics.fill(listX + 2, ry, listX + 2 + itemRowW, ry + rowH - 1, rowBg);
                drawBoxOutline(graphics, listX + 2, ry, itemRowW, rowH - 1, rowBorder);

                ItemStack proto = entry.getPrototype();
                graphics.item(proto, listX + 4, ry + 2);

                String name = proto.getHoverName().getString();
                if (name.length() > 20) name = name.substring(0, 19) + "...";
                drawFlatText(graphics, name, listX + 24, ry + 3, isSelected ? 0xFF00E5FF : 0xFFE0E0E0);
                drawFlatText(graphics, "x" + formatCount(entry.getCount()), listX + 24, ry + 12, 0xFF8899A6);
            }

            if (hasScrollbar) {
                int trackX = listX + listW - 6;
                int trackY = listY + 2;
                int trackH = listH - 4;
                graphics.fill(trackX, trackY, trackX + 3, trackY + trackH, 0xFF1E2832);

                int thumbH = Math.max(6, trackH * visibleRows / stored.size());
                int thumbY = trackY + (int) ((trackH - thumbH) * ((double) purgeScrollOffset / maxScroll));
                graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFF00E5FF);
            }
        }

        // Action Buttons spanning [x + 8, x + 248] (w: 76 each with 6px gaps)
        // 1. Purge Selected (Void)
        int pBtnX = x + 8;
        int pBtnY = y + 108;
        int pBtnW = 76;
        int pBtnH = 18;
        boolean pBtnHover = insideRect(mouseX, mouseY, pBtnX, pBtnY, pBtnW, pBtnH);
        graphics.fill(pBtnX, pBtnY, pBtnX + pBtnW, pBtnY + pBtnH, pBtnHover ? 0xFF3A1818 : 0xFF281010);
        drawBoxOutline(graphics, pBtnX, pBtnY, pBtnW, pBtnH, pBtnHover ? 0xFFFF3333 : 0xFFC0392B);
        drawFlatCenteredText(graphics, "Void", pBtnX + pBtnW / 2, pBtnY + 5, pBtnHover ? 0xFFFFFFFF : 0xFFFF5555);

        // 2. Eject Selected
        int eBtnX = x + 90;
        int eBtnY = y + 108;
        int eBtnW = 76;
        int eBtnH = 18;
        boolean eBtnHover = insideRect(mouseX, mouseY, eBtnX, eBtnY, eBtnW, eBtnH);
        graphics.fill(eBtnX, eBtnY, eBtnX + eBtnW, eBtnY + eBtnH, eBtnHover ? 0xFF18303A : 0xFF102028);
        drawBoxOutline(graphics, eBtnX, eBtnY, eBtnW, eBtnH, eBtnHover ? 0xFF00E5FF : 0xFF00A8A8);
        drawFlatCenteredText(graphics, "Eject", eBtnX + eBtnW / 2, eBtnY + 5, eBtnHover ? 0xFFFFFFFF : 0xFF00E5FF);

        // 3. Purge Non-Matching (Filter Clean)
        int pnmBtnX = x + 172;
        int pnmBtnY = y + 108;
        int pnmBtnW = 76;
        int pnmBtnH = 18;
        boolean pnmHover = insideRect(mouseX, mouseY, pnmBtnX, pnmBtnY, pnmBtnW, pnmBtnH);
        graphics.fill(pnmBtnX, pnmBtnY, pnmBtnX + pnmBtnW, pnmBtnY + pnmBtnH, pnmHover ? 0xFF3A2E14 : 0xFF281E0C);
        drawBoxOutline(graphics, pnmBtnX, pnmBtnY, pnmBtnW, pnmBtnH, pnmHover ? 0xFFFFD700 : 0xFFD4AC0D);
        drawFlatCenteredText(graphics, "Clean", pnmBtnX + pnmBtnW / 2, pnmBtnY + 5, pnmHover ? 0xFFFFFFFF : 0xFFFFD700);

        // Tooltips for Tab 2
        if (hoveredItemEntry != null) {
            ItemStack proto = hoveredItemEntry.getPrototype();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    proto.getHoverName().copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD),
                    Component.literal("Stored: " + formatCount(hoveredItemEntry.getCount())).withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to select for Void/Eject").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (pBtnHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Void Selected Item").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD),
                    Component.literal("Permanently deletes the selected item from the active disk.").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (eBtnHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Eject Selected Item").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                    Component.literal("Ejects up to 1 stack into adjacent chests or player inventory.").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (pnmHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Filter Clean (Purge Non-Matching)").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD),
                    Component.literal("Analyzes Tab 2 partition/tag rules and removes all items that violate them!").withStyle(ChatFormatting.YELLOW)
            ), mouseX, mouseY);
        }
    }

    private String getDriveSummary(ItemStack drive) {
        if (drive.getItem() instanceof ItemDiskDriveItem itemDrive) {
            DriveTier tier = itemDrive.getTier();
            return tier.getDisplayName() + " (" + tier.getByteLabel() + ")";
        } else if (drive.getItem() instanceof FluidDiskDriveItem fluidDrive) {
            DriveTier tier = fluidDrive.getTier();
            return tier.getDisplayName() + " Fluid";
        }
        return "Unknown";
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Player inventory label aligned above player inventory slots
        graphics.text(this.font, this.playerInventoryTitle, DiskWorkbenchMenu.INV_X, DiskWorkbenchMenu.INV_Y - 9, 0xFF8899A6, false);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        int x = this.leftPos;
        int y = this.topPos;

        // Check Top Tabs
        for (int i = 0; i < 3; i++) {
            int curX = x + TAB_START_X + i * (TAB_W + TAB_GAP);
            if (insideRect(mouseX, mouseY, curX, y + 5, TAB_W, 14)) {
                this.menu.setActiveTab(i);
                this.ruleInput.visible = (i == 1);
                this.ruleInput.setEditable(i == 1);
                if (i != 1) {
                    this.ruleInput.setFocused(false);
                    if (this.getFocused() == this.ruleInput) {
                        this.setFocused(null);
                    }
                }
                ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(9, i, "", ItemStack.EMPTY));
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        }

        int activeTab = this.menu.getActiveTab();

        // Focus management for ruleInput on Tab 1
        if (activeTab == 1) {
            boolean clickedInput = this.ruleInput.visible && this.ruleInput.isMouseOver(mouseX, mouseY);
            if (clickedInput) {
                if (button == 1) { // Right-click clears input field
                    this.ruleInput.setValue("");
                }
                this.setFocused(this.ruleInput);
                this.ruleInput.setFocused(true);
                return this.ruleInput.mouseClicked(event, doubleClick);
            } else {
                this.ruleInput.setFocused(false);
                if (this.getFocused() == this.ruleInput) {
                    this.setFocused(null);
                }
            }
        }

        // Tab 0 Clicks
        if (activeTab == 0) {
            int btnW = 110;
            int btnH = 18;
            int btnX = x + 73;
            int btnY = y + 84;
            if (insideRect(mouseX, mouseY, btnX, btnY, btnW, btnH)) {
                ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(0, 0, "", ItemStack.EMPTY));
                return true;
            }
        }
        // Tab 1 Clicks
        else if (activeTab == 1) {
            // Mode Toggle
            if (insideRect(mouseX, mouseY, x + 48, y + 32, 96, 18)) {
                ItemStack active = this.menu.getSlot(0).getItem();
                ItemDiskDriveItem.FilterMode current = ItemDiskDriveItem.getFilterMode(active);
                ItemDiskDriveItem.FilterMode next = switch (current) {
                    case NONE -> ItemDiskDriveItem.FilterMode.WHITELIST;
                    case WHITELIST -> ItemDiskDriveItem.FilterMode.BLACKLIST;
                    case BLACKLIST -> ItemDiskDriveItem.FilterMode.NONE;
                };
                ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(1, next.ordinal(), "", ItemStack.EMPTY));
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }

            // Block NBT-Heavy Toggle
            if (insideRect(mouseX, mouseY, x + 152, y + 32, 96, 18)) {
                ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(4, 0, "", ItemStack.EMPTY));
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }

            // [+ Add] Button
            if (insideRect(mouseX, mouseY, x + 208, y + 56, 40, 16)) {
                submitRuleInput();
                return true;
            }

            // Preset Buttons
            String[] presetTags = new String[]{"#c:ores", "#c:ingots", "#c:gems", "#c:raw_materials", "#c:tools", "#c:armor", "#c:foods", "#c:enchantables"};
            int[] btnWidths = new int[]{55, 55, 55, 57, 55, 55, 55, 57};
            int[] btnXOffsets = new int[]{8, 69, 130, 191, 8, 69, 130, 191};
            int[] btnYOffsets = new int[]{76, 76, 76, 76, 91, 91, 91, 91};
            for (int i = 0; i < presetTags.length; i++) {
                int bx = x + btnXOffsets[i];
                int by = y + btnYOffsets[i];
                int bw = btnWidths[i];
                if (insideRect(mouseX, mouseY, bx, by, bw, 12)) {
                    ItemStack active = this.menu.getSlot(0).getItem();
                    List<String> tags = ItemDiskDriveItem.getTagFilters(active);
                    String targetTag = presetTags[i];
                    boolean isActive = tags.contains(targetTag) || tags.contains(targetTag.substring(1))
                            || (targetTag.equals("#c:foods") && (tags.contains("#c:food") || tags.contains("c:food")));
                    if (isActive) {
                        String toRemove = (targetTag.equals("#c:foods") && (tags.contains("#c:food") || tags.contains("c:food"))) ? "#c:food" : targetTag;
                        ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(3, 0, toRemove, ItemStack.EMPTY));
                    } else {
                        ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(2, 0, targetTag, ItemStack.EMPTY));
                    }
                    Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.1F));
                    return true;
                }
            }

            // Remove rule button [x]
            ItemStack active = this.menu.getSlot(0).getItem();
            List<String> allRules = new ArrayList<>();
            if (!active.isEmpty() && active.getItem() instanceof ItemDiskDriveItem) {
                for (String t : ItemDiskDriveItem.getTagFilters(active)) {
                    if (t.startsWith("#")) {
                        allRules.add(t);
                    } else {
                        Identifier id = Identifier.tryParse(t);
                        if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                            allRules.add(t);
                        } else {
                            allRules.add("#" + t);
                        }
                    }
                }
                for (String m : ItemDiskDriveItem.getModFilters(active)) {
                    allRules.add(m.startsWith("@") ? m : "@" + m);
                }
            }
            int listX = x + 8;
            int listY = y + 106;
            int listW = 240;
            int visibleRows = 2;
            int rowH = 12;
            int maxScroll = Math.max(0, allRules.size() - visibleRows);
            int startRule = Mth.clamp(rulesScrollOffset, 0, maxScroll);
            boolean hasScrollbar = allRules.size() > visibleRows;
            int rx = hasScrollbar ? (listX + listW - 19) : (listX + listW - 14);

            for (int i = 0; i < visibleRows && (startRule + i) < allRules.size(); i++) {
                int ruleIndex = startRule + i;
                String r = allRules.get(ruleIndex);
                int ry = listY + 1 + i * rowH;
                if (insideRect(mouseX, mouseY, rx - 1, ry, 12, 10)) {
                    ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(3, 0, r, ItemStack.EMPTY));
                    Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 0.9F));
                    return true;
                }
            }

            // Copy from Disk Contents
            if (insideRect(mouseX, mouseY, x + 38, y + 134, 180, 13)) {
                ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(5, 0, "", ItemStack.EMPTY));
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.2F));
                return true;
            }
        }
        // Tab 2 Clicks
        else if (activeTab == 2) {
            ItemStack active = this.menu.getSlot(0).getItem();
            var registries = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.registryAccess() : null;
            List<StoredItemStack> stored = (registries != null && active.getItem() instanceof ItemDiskDriveItem) ? ItemDiskDriveItem.loadItems(registries, active) : List.of();

            // Item Row selection
            int listX = x + 48;
            int listY = y + 34;
            int listW = 200;
            int rowH = 22;
            boolean hasScrollbar = stored.size() > 3;
            int itemRowW = hasScrollbar ? (listW - 10) : (listW - 4);
            for (int i = 0; i < 3 && (purgeScrollOffset + i) < stored.size(); i++) {
                int index = purgeScrollOffset + i;
                int ry = listY + 1 + i * rowH;
                if (insideRect(mouseX, mouseY, listX + 2, ry, itemRowW, rowH - 1)) {
                    this.selectedPurgeIndex = index;
                    Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
            }

            // Purge Selected (Void)
            if (insideRect(mouseX, mouseY, x + 8, y + 108, 76, 18)) {
                if (selectedPurgeIndex >= 0 && selectedPurgeIndex < stored.size()) {
                    ItemStack proto = stored.get(selectedPurgeIndex).getPrototype();
                    ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(6, 0, "", proto));
                    this.selectedPurgeIndex = -1;
                }
                return true;
            }

            // Eject Selected
            if (insideRect(mouseX, mouseY, x + 90, y + 108, 76, 18)) {
                if (selectedPurgeIndex >= 0 && selectedPurgeIndex < stored.size()) {
                    ItemStack proto = stored.get(selectedPurgeIndex).getPrototype();
                    ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(7, 0, "", proto));
                }
                return true;
            }

            // Purge Non-Matching (Filter Clean)
            if (insideRect(mouseX, mouseY, x + 172, y + 108, 76, 18)) {
                ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(8, 0, "", ItemStack.EMPTY));
                this.selectedPurgeIndex = -1;
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int x = this.leftPos;
        int y = this.topPos;
        if (this.menu.getActiveTab() == 2 && insideRect(mouseX, mouseY, x + 48, y + 34, 200, 68)) {
            ItemStack active = this.menu.getSlot(0).getItem();
            var registries = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.registryAccess() : null;
            int count = (registries != null && active.getItem() instanceof ItemDiskDriveItem) ? ItemDiskDriveItem.loadItems(registries, active).size() : 0;
            int maxScroll = Math.max(0, count - 3);
            this.purgeScrollOffset = Mth.clamp(this.purgeScrollOffset - (int) Math.signum(scrollY), 0, maxScroll);
            return true;
        } else if (this.menu.getActiveTab() == 1 && insideRect(mouseX, mouseY, x + 8, y + 106, 240, 26)) {
            ItemStack active = this.menu.getSlot(0).getItem();
            int count = ItemDiskDriveItem.getTagFilters(active).size() + ItemDiskDriveItem.getModFilters(active).size();
            int maxScroll = Math.max(0, count - 2);
            this.rulesScrollOffset = Mth.clamp(this.rulesScrollOffset - (int) Math.signum(scrollY), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (this.menu.getActiveTab() == 1 && this.ruleInput != null && this.ruleInput.visible && this.ruleInput.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                this.ruleInput.setFocused(false);
                if (this.getFocused() == this.ruleInput) {
                    this.setFocused(null);
                }
                this.onClose();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                submitRuleInput();
                return true;
            }
            if (this.ruleInput.keyPressed(event)) {
                return true;
            }
            // Suppress inventory-close key ('E') and any other container keys while focused
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected boolean checkHotbarKeyPressed(net.minecraft.client.input.KeyEvent event) {
        if (this.menu.getActiveTab() == 1 && this.ruleInput != null && this.ruleInput.visible && this.ruleInput.isFocused()) {
            return false;
        }
        return super.checkHotbarKeyPressed(event);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (this.menu.getActiveTab() == 1 && this.ruleInput != null && this.ruleInput.visible && this.ruleInput.isFocused()) {
            if (this.ruleInput.charTyped(event)) {
                return true;
            }
            return true;
        }
        return super.charTyped(event);
    }

    private void submitRuleInput() {
        String text = this.ruleInput.getValue().trim();
        if (text.isEmpty()) return;

        var registries = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.registryAccess() : null;
        if (!ItemDiskDriveItem.isValidRule(text, registries)) {
            this.inputErrorUntil = System.currentTimeMillis() + 2500L;
            this.inputErrorMessage = "Invalid item, #tag, or @modid";
            Minecraft.getInstance().getSoundManager().play(
                    net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                            SoundEvents.CHEST_LOCKED, 1.2F
                    )
            );
            return;
        }

        ClientPacketDistributor.sendToServer(new DiskWorkbenchActionPayload(2, 0, text, ItemStack.EMPTY));
        this.ruleInput.setValue("");
        this.inputErrorUntil = 0;
        this.inputErrorMessage = "";
        Minecraft.getInstance().getSoundManager().play(
                net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        SoundEvents.UI_BUTTON_CLICK, 1.2F
                )
        );
    }

    private static String formatCount(long count) {
        if (count < 1_000) return String.valueOf(count);
        if (count < 1_000_000) return String.format("%.1fK", count / 1_000.0);
        return String.format("%.1fM", count / 1_000_000.0);
    }

    private boolean insideRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void drawMainChassis(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        graphics.fill(x + 2, y, x + w - 2, y + h, 0xFF161B22);
        graphics.fill(x, y + 2, x + w, y + h - 2, 0xFF161B22);
        graphics.fill(x + 3, y + 1, x + w - 3, y + h - 1, 0xFF3A4450);
        graphics.fill(x + 1, y + 3, x + w - 1, y + h - 3, 0xFF3A4450);
        graphics.fill(x + 2, y + 2, x + w - 2, y + 3, 0xFF687482);
        graphics.fill(x + 2, y + 2, x + 3, y + h - 2, 0xFF687482);
        graphics.fill(x + 2, y + h - 3, x + w - 2, y + h - 2, 0xFF252C34);
        graphics.fill(x + w - 3, y + 2, x + w - 2, y + h - 2, 0xFF252C34);
        graphics.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF4A5562);
    }

    private void drawGroove(GuiGraphicsExtractor graphics, int x, int y, int w) {
        graphics.fill(x, y, x + w, y + 1, 0xFF3A4450);
        graphics.fill(x, y + 1, x + w, y + 2, 0xFF5A6674);
    }

    private void drawTechSlot(GuiGraphicsExtractor graphics, int sx, int sy) {
        graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF252C34);
        graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF1E242C);
        graphics.fill(sx, sy, sx + 16, sy + 1, 0xFF14181E);
        graphics.fill(sx, sy, sx + 1, sy + 16, 0xFF14181E);
        graphics.fill(sx + 1, sy + 15, sx + 16, sy + 16, 0xFF2C3540);
        graphics.fill(sx + 15, sy + 1, sx + 16, sy + 16, 0xFF2C3540);
    }

    private void drawBoxOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private void drawFlatText(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        graphics.text(this.font, text, x, y, color, false);
    }

    private void drawFlatCenteredText(GuiGraphicsExtractor graphics, String text, int centerX, int y, int color) {
        int width = this.font.width(text);
        graphics.text(this.font, text, centerX - (width / 2), y, color, false);
    }
}
