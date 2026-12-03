package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.entity.PipeMode;
import com.cosmicchew.terminalmod.menu.ItemPipeMenu;
import com.cosmicchew.terminalmod.network.PipeConfigPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

public class ItemPipeScreen extends AbstractContainerScreen<ItemPipeMenu> {

    public ItemPipeScreen(ItemPipeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 196);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;
        int w = this.imageWidth;
        int h = this.imageHeight;

        // Main Metallic Chassis (Terminal Tech Theme)
        drawMainChassis(graphics, x, y, w, h);

        // Header Title Plate (shows which face is being configured)
        graphics.fill(x + 7, y + 5, x + w - 7, y + 18, 0xFF353E4A);
        graphics.fill(x + 7, y + 17, x + w - 7, y + 18, 0xFF222830);
        graphics.fill(x + 7, y + 5, x + 8, y + 18, 0xFF5A6674);
        String faceName = formatFaceName(this.menu.getFace());
        drawFlatCenteredText(graphics, "Item Pipe (" + faceName + ")", x + w / 2, y + 7, 0xFFFFFFFF);

        // Groove Divider
        drawGroove(graphics, x + 6, y + 19, w - 12);

        // Row 1: Mode Button (x: 8, y: 22, w: 76, h: 13)
        boolean modeHover = insideRect(mouseX, mouseY, x + 8, y + 22, 76, 13);
        PipeMode mode = this.menu.getMode();
        int modeBg = switch (mode) {
            case PASSIVE -> (modeHover ? 0xFF223548 : 0xFF162432);
            case EXTRACT -> (modeHover ? 0xFF1E4630 : 0xFF143022);
            case REQUEST -> (modeHover ? 0xFF4A2E18 : 0xFF321F10);
        };
        int modeBorder = switch (mode) {
            case PASSIVE -> 0xFF00E5FF;
            case EXTRACT -> 0xFF2ECC71;
            case REQUEST -> 0xFFFFAA00;
        };
        graphics.fill(x + 8, y + 22, x + 84, y + 35, modeBg);
        drawBoxOutline(graphics, x + 8, y + 22, 76, 13, modeBorder);
        drawFlatCenteredText(graphics, mode.getLabel(), x + 46, y + 24, modeBorder);

        // Row 1: Filter Type Toggle Button (Whitelist vs Blacklist) (x: 92, y: 22, w: 76, h: 13)
        boolean filterHover = insideRect(mouseX, mouseY, x + 92, y + 22, 76, 13);
        boolean blacklist = this.menu.isBlacklist();
        int filterBg = blacklist ? (filterHover ? 0xFF4A1818 : 0xFF301212) : (filterHover ? 0xFF1E4630 : 0xFF143022);
        int filterBorder = blacklist ? 0xFFE74C3C : 0xFF2ECC71;
        graphics.fill(x + 92, y + 22, x + 168, y + 35, filterBg);
        drawBoxOutline(graphics, x + 92, y + 22, 76, 13, filterBorder);
        drawFlatCenteredText(graphics, blacklist ? "Blacklist" : "Whitelist", x + 130, y + 24, filterBorder);

        // Row 2: Advanced Filter Toggles (y: 37, h: 12)
        // 2A: Match NBT / Components (x: 8, w: 50)
        boolean nbt = this.menu.isMatchNbt();
        boolean nbtHover = insideRect(mouseX, mouseY, x + 8, y + 37, 50, 12);
        int nbtBg = nbt ? (nbtHover ? 0xFF1B3D4A : 0xFF122832) : (nbtHover ? 0xFF252C34 : 0xFF1A1F25);
        int nbtBorder = nbt ? 0xFF00E5FF : 0xFF5A6674;
        graphics.fill(x + 8, y + 37, x + 58, y + 49, nbtBg);
        drawBoxOutline(graphics, x + 8, y + 37, 50, 12, nbtBorder);
        drawFlatCenteredText(graphics, nbt ? "NBT: Strict" : "NBT: Any", x + 33, y + 39, nbtBorder);

        // 2B: Match Item Tag (x: 62, w: 48)
        boolean tag = this.menu.isMatchTag();
        boolean tagHover = insideRect(mouseX, mouseY, x + 62, y + 37, 48, 12);
        int tagBg = tag ? (tagHover ? 0xFF1E3828 : 0xFF14241B) : (tagHover ? 0xFF252C34 : 0xFF1A1F25);
        int tagBorder = tag ? 0xFF2ECC71 : 0xFF5A6674;
        graphics.fill(x + 62, y + 37, x + 110, y + 49, tagBg);
        drawBoxOutline(graphics, x + 62, y + 37, 48, 12, tagBorder);
        drawFlatCenteredText(graphics, tag ? "Tag: ON" : "Tag: OFF", x + 86, y + 39, tagBorder);

        // 2C: Routing Mode: Nearest vs Round-Robin (x: 114, w: 54)
        boolean rr = this.menu.isRoundRobin();
        boolean rrHover = insideRect(mouseX, mouseY, x + 114, y + 37, 54, 12);
        int rrBg = rr ? (rrHover ? 0xFF3D2A18 : 0xFF2A1C10) : (rrHover ? 0xFF1B3D4A : 0xFF122832);
        int rrBorder = rr ? 0xFFFFB000 : 0xFF00E5FF;
        graphics.fill(x + 114, y + 37, x + 168, y + 49, rrBg);
        drawBoxOutline(graphics, x + 114, y + 37, 54, 12, rrBorder);
        drawFlatCenteredText(graphics, rr ? "Round-Robin" : "Nearest", x + 141, y + 39, rrBorder);

        // Row 3: Rate Controls & Upgrades (y: 72)
        drawFlatText(graphics, "Rate:", x + 8, y + 74, 0xFF8899A6);
        int rate = this.menu.getTransferAmount();
        drawFlatText(graphics, rate + "x", x + 34, y + 74, 0xFF00E5FF);

        // Rate buttons
        drawRateButton(graphics, mouseX, mouseY, x + 56, y + 72, 14, 12, "-", 0xFFFFFFFF);
        drawRateButton(graphics, mouseX, mouseY, x + 72, y + 72, 14, 12, "+", 0xFFFFFFFF);
        drawRateButton(graphics, mouseX, mouseY, x + 88, y + 72, 19, 12, "16x", 0xFF00E5FF);
        drawRateButton(graphics, mouseX, mouseY, x + 109, y + 72, 19, 12, "64x", 0xFF2ECC71);

        // Render crisp 18x18 recessed slot frames for all slots
        for (Slot slot : this.menu.slots) {
            drawTechSlot(graphics, x + slot.x - 1, y + slot.y - 1);
        }

        // Upgrade slot ghost icons / hints when empty
        Slot speedSlot = this.menu.slots.get(9);
        if (!speedSlot.hasItem()) {
            drawFlatCenteredText(graphics, "S", x + speedSlot.x + 8, y + speedSlot.y + 4, 0xFF00A2B4);
        }
        Slot stackSlot = this.menu.slots.get(10);
        if (!stackSlot.hasItem()) {
            drawFlatCenteredText(graphics, "+", x + stackSlot.x + 8, y + stackSlot.y + 4, 0xFF279654);
        }

        // Groove Divider above player inventory
        drawGroove(graphics, x + 6, y + 96, w - 12);

        // Player Inventory Section
        drawFlatText(graphics, "Inventory", x + 8, y + 102, 0xFF8899A6);

        // Hotbar divider line
        graphics.fill(x + 8, y + 169, x + 168, y + 170, 0xFF3A4450);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Suppress default container title rendering
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);

        int x = this.leftPos;
        int y = this.topPos;

        if (insideRect(mouseX, mouseY, x + 8, y + 22, 76, 13)) {
            PipeMode mode = this.menu.getMode();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Mode: " + mode.getLabel()).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("PASSIVE: AE2-style storage bus (indexed without auto-draining).").withStyle(ChatFormatting.GRAY),
                    Component.literal("EXTRACT: Autonomously pulls items into connected destinations.").withStyle(ChatFormatting.GRAY),
                    Component.literal("REQUEST: Autonomously pulls matching items into adjacent inventory.").withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to cycle mode").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 92, y + 22, 76, 13)) {
            boolean blacklist = this.menu.isBlacklist();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Filter Mode: " + (blacklist ? "Blacklist" : "Whitelist"))
                            .withStyle(blacklist ? ChatFormatting.RED : ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.literal(blacklist ? "Transfer all items EXCEPT those in filter slots." : "Only transfer items matching filter slots.")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle filter mode").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 8, y + 37, 50, 12)) {
            boolean nbt = this.menu.isMatchNbt();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("NBT / Component Matching: " + (nbt ? "Strict" : "Any"))
                            .withStyle(nbt ? ChatFormatting.AQUA : ChatFormatting.GRAY, ChatFormatting.BOLD),
                    Component.literal(nbt ? "Requires exact item components, durability, and NBT data." : "Matches base item ID, ignoring damage and custom data.")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 62, y + 37, 48, 12)) {
            boolean tag = this.menu.isMatchTag();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Tag Matching: " + (tag ? "Enabled" : "Disabled"))
                            .withStyle(tag ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD),
                    Component.literal("Matches items sharing any tag (#c:, #minecraft:) with filter items.")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 114, y + 37, 54, 12)) {
            boolean rr = this.menu.isRoundRobin();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Routing Mode: " + (rr ? "Round-Robin" : "Nearest-First"))
                            .withStyle(rr ? ChatFormatting.GOLD : ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal(rr ? "Distributes extracted items evenly across all connected destinations." : "Always fills the physically closest connected destination first.")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 134, y + 72, 18, 18)) {
            Slot slot = this.menu.slots.get(9);
            if (!slot.hasItem()) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Upgrade Slot: Speed").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Insert Speed Upgrade cards to reduce conduit tick interval.").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
        } else if (insideRect(mouseX, mouseY, x + 152, y + 72, 18, 18)) {
            Slot slot = this.menu.slots.get(10);
            if (!slot.hasItem()) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Upgrade Slot: Stack").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                        Component.literal("Insert Stack Upgrade cards to boost items transferred per cycle.").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int x = this.leftPos;
        int y = this.topPos;

        // Mode toggle
        if (insideRect(event.x(), event.y(), x + 8, y + 22, 76, 13)) {
            PipeMode next = switch (this.menu.getMode()) {
                case PASSIVE -> PipeMode.EXTRACT;
                case EXTRACT -> PipeMode.REQUEST;
                case REQUEST -> PipeMode.PASSIVE;
            };
            this.menu.setMode(next);
            syncConfig();
            return true;
        }

        // Whitelist / Blacklist toggle
        if (insideRect(event.x(), event.y(), x + 92, y + 22, 76, 13)) {
            this.menu.setBlacklist(!this.menu.isBlacklist());
            syncConfig();
            return true;
        }

        // Match NBT toggle
        if (insideRect(event.x(), event.y(), x + 8, y + 37, 50, 12)) {
            this.menu.setMatchNbt(!this.menu.isMatchNbt());
            syncConfig();
            return true;
        }

        // Match Tag toggle
        if (insideRect(event.x(), event.y(), x + 62, y + 37, 48, 12)) {
            this.menu.setMatchTag(!this.menu.isMatchTag());
            syncConfig();
            return true;
        }

        // Routing toggle
        if (insideRect(event.x(), event.y(), x + 114, y + 37, 54, 12)) {
            this.menu.setRoundRobin(!this.menu.isRoundRobin());
            syncConfig();
            return true;
        }

        // Decrement amount
        if (insideRect(event.x(), event.y(), x + 56, y + 72, 14, 12)) {
            int delta = isShiftDown() ? 8 : 1;
            this.menu.setTransferAmount(this.menu.getTransferAmount() - delta);
            syncConfig();
            return true;
        }

        // Increment amount
        if (insideRect(event.x(), event.y(), x + 72, y + 72, 14, 12)) {
            int delta = isShiftDown() ? 8 : 1;
            this.menu.setTransferAmount(this.menu.getTransferAmount() + delta);
            syncConfig();
            return true;
        }

        // Quick 16x amount
        if (insideRect(event.x(), event.y(), x + 88, y + 72, 19, 12)) {
            this.menu.setTransferAmount(16);
            syncConfig();
            return true;
        }

        // Max 64 amount
        if (insideRect(event.x(), event.y(), x + 109, y + 72, 19, 12)) {
            this.menu.setTransferAmount(64);
            syncConfig();
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    private void syncConfig() {
        ClientPacketDistributor.sendToServer(new PipeConfigPayload(
                this.menu.getPipePos(),
                this.menu.getMode().ordinal(),
                this.menu.isBlacklist(),
                this.menu.getTransferAmount(),
                "",
                this.menu.isMatchNbt(),
                this.menu.isMatchTag(),
                this.menu.isRoundRobin(),
                this.menu.getFace().get3DDataValue()
        ));
    }

    private static String formatFaceName(net.minecraft.core.Direction face) {
        if (face == null) return "North";
        String name = face.getName();
        return name.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + name.substring(1);
    }

    private boolean insideRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static boolean isShiftDown() {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), InputConstants.KEY_RSHIFT);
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

    private void drawRateButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int bx, int by, int bw, int bh, String text, int textColor) {
        boolean hover = insideRect(mouseX, mouseY, bx, by, bw, bh);
        int fill = hover ? 0xFF353E4A : 0xFF222C38;
        int border = hover ? 0xFF687482 : 0xFF3A4450;
        graphics.fill(bx, by, bx + bw, by + bh, fill);
        drawBoxOutline(graphics, bx, by, bw, bh, border);
        drawFlatCenteredText(graphics, text, bx + bw / 2, by + (bh - 8) / 2, hover ? 0xFFFFFFFF : textColor);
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
