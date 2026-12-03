package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.menu.UniversalCableMenu;
import com.cosmicchew.terminalmod.network.UniversalCableConfigPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

public class UniversalCableScreen extends AbstractContainerScreen<UniversalCableMenu> {
    private static final String[] SIDE_NAMES = {"D", "U", "N", "S", "W", "E"};

    public UniversalCableScreen(UniversalCableMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 196);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Suppress default labels to avoid overlap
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
        drawFlatCenteredText(graphics, "Universal Cable (" + faceName + ")", x + w / 2, y + 7, 0xFFFFFFFF);

        // Groove Divider
        drawGroove(graphics, x + 6, y + 19, w - 12);

        // 1. Channel Toggle Pills (Items, Fluids, Power) at y: 22 - 52px each
        boolean itemOn = this.menu.isItemChannelEnabled();
        boolean fluidOn = this.menu.isFluidChannelEnabled();
        boolean energyOn = this.menu.isEnergyChannelEnabled();

        drawChannelPill(graphics, mouseX, mouseY, x + 8, y + 22, 52, 13, "Items", itemOn, 0xFF2ECC71);
        drawChannelPill(graphics, mouseX, mouseY, x + 62, y + 22, 52, 13, "Fluids", fluidOn, 0xFF00E5FF);
        drawChannelPill(graphics, mouseX, mouseY, x + 116, y + 22, 52, 13, "Power", energyOn, 0xFFFFB000);

        // 2. 6 Directional Side Mode Pills (D, U, N, S, W, E) at y: 37
        for (int i = 0; i < 6; i++) {
            CableSideMode mode = this.menu.getSideMode(i);
            int pillX = x + 8 + i * 27;
            drawSidePill(graphics, mouseX, mouseY, pillX, y + 37, 25, 12, SIDE_NAMES[i], mode);
        }

        // 3. Advanced Filter Toggles (y: 52, h: 12)
        // 3A: Whitelist / Blacklist (x: 8, w: 46)
        boolean blacklist = this.menu.isBlacklist();
        drawFilterToggle(graphics, mouseX, mouseY, x + 8, y + 52, 46, 12, blacklist);

        // 3B: Match NBT / Components (x: 58, w: 36)
        boolean nbt = this.menu.isMatchNbt();
        boolean nbtHover = insideRect(mouseX, mouseY, x + 58, y + 52, 36, 12);
        int nbtBg = nbt ? (nbtHover ? 0xFF1B3D4A : 0xFF122832) : (nbtHover ? 0xFF252C34 : 0xFF1A1F25);
        int nbtBorder = nbt ? 0xFF00E5FF : 0xFF5A6674;
        graphics.fill(x + 58, y + 52, x + 94, y + 64, nbtBg);
        drawBoxOutline(graphics, x + 58, y + 52, 36, 12, nbtBorder);
        drawFlatCenteredText(graphics, nbt ? "NBT" : "Any", x + 76, y + 54, nbtBorder);

        // 3C: Match Tag (x: 98, w: 34)
        boolean tag = this.menu.isMatchTag();
        boolean tagHover = insideRect(mouseX, mouseY, x + 98, y + 52, 34, 12);
        int tagBg = tag ? (tagHover ? 0xFF1E3828 : 0xFF14241B) : (tagHover ? 0xFF252C34 : 0xFF1A1F25);
        int tagBorder = tag ? 0xFF2ECC71 : 0xFF5A6674;
        graphics.fill(x + 98, y + 52, x + 132, y + 64, tagBg);
        drawBoxOutline(graphics, x + 98, y + 52, 34, 12, tagBorder);
        drawFlatCenteredText(graphics, tag ? "#Tag" : "Tag", x + 115, y + 54, tagBorder);

        // 3D: Routing (x: 136, w: 32)
        boolean rr = this.menu.isRoundRobin();
        boolean rrHover = insideRect(mouseX, mouseY, x + 136, y + 52, 32, 12);
        int rrBg = rr ? (rrHover ? 0xFF3D2A18 : 0xFF2A1C10) : (rrHover ? 0xFF1B3D4A : 0xFF122832);
        int rrBorder = rr ? 0xFFFFB000 : 0xFF00E5FF;
        graphics.fill(x + 136, y + 52, x + 168, y + 64, rrBg);
        drawBoxOutline(graphics, x + 136, y + 52, 32, 12, rrBorder);
        drawFlatCenteredText(graphics, rr ? "RR" : "Near", x + 152, y + 54, rrBorder);

        // 4. Upgrades Label (y: 93)
        drawFlatText(graphics, "Upgrades:", x + 8, y + 93, 0xFF8899A6);

        // 5. Render crisp 18x18 recessed slot frames for EVERY slot in menu.slots
        for (Slot slot : this.menu.slots) {
            drawTechSlot(graphics, x + slot.x - 1, y + slot.y - 1);
        }

        // Upgrade slot ghost hints when empty
        Slot speedSlot = this.menu.slots.get(9);
        if (!speedSlot.hasItem()) {
            drawFlatCenteredText(graphics, "S", x + speedSlot.x + 8, y + speedSlot.y + 4, 0xFF00A2B4);
        }
        Slot stackSlot = this.menu.slots.get(10);
        if (!stackSlot.hasItem()) {
            drawFlatCenteredText(graphics, "+", x + stackSlot.x + 8, y + stackSlot.y + 4, 0xFF279654);
        }

        // Groove Divider above player inventory
        drawGroove(graphics, x + 6, y + 109, w - 12);

        // Player Inventory Section label
        drawFlatText(graphics, "Inventory", x + 8, y + 112, 0xFF8899A6);

        // Hotbar subtle divider line
        graphics.fill(x + 8, y + 169, x + 168, y + 170, 0xFF3A4450);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        renderCustomTooltips(graphics, mouseX, mouseY);
    }

    private void renderCustomTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // 1. Channel Toggle Tooltips at y: 22
        if (insideRect(mouseX, mouseY, x + 8, y + 22, 52, 13)) {
            boolean on = this.menu.isItemChannelEnabled();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Item Channel: " + (on ? "Enabled" : "Disabled"))
                            .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal("Routes items autonomously between connected inventories.").withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
        } else if (insideRect(mouseX, mouseY, x + 62, y + 22, 52, 13)) {
            boolean on = this.menu.isFluidChannelEnabled();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Fluid Channel: " + (on ? "Enabled" : "Disabled"))
                            .withStyle(on ? ChatFormatting.AQUA : ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal("Routes fluids autonomously between connected tanks & generators.").withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
        } else if (insideRect(mouseX, mouseY, x + 116, y + 22, 52, 13)) {
            boolean on = this.menu.isEnergyChannelEnabled();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Power Channel: " + (on ? "Enabled" : "Disabled"))
                            .withStyle(on ? ChatFormatting.GOLD : ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal("Distributes Forge Energy autonomously across the cable network.").withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 2. Directional Button Tooltips at y: 37
        Level clientLevel = Minecraft.getInstance().level;
        BlockPos cablePos = this.menu.getCablePos();

        for (int i = 0; i < 6; i++) {
            int pillX = x + 8 + i * 27;
            if (insideRect(mouseX, mouseY, pillX, y + 37, 25, 12)) {
                Direction dir = Direction.from3DDataValue(i);
                String dirName = switch (dir) {
                    case DOWN -> "Down";
                    case UP -> "Up";
                    case NORTH -> "North";
                    case SOUTH -> "South";
                    case WEST -> "West";
                    case EAST -> "East";
                };

                BlockPos adjPos = cablePos.relative(dir);
                Component blockName;
                boolean isAir = false;

                if (clientLevel != null && clientLevel.isLoaded(adjPos)) {
                    BlockState adjState = clientLevel.getBlockState(adjPos);
                    if (adjState.isAir()) {
                        blockName = Component.literal("Empty");
                        isAir = true;
                    } else {
                        blockName = adjState.getBlock().getName();
                    }
                } else {
                    blockName = Component.literal("Empty");
                    isAir = true;
                }

                Component line1 = Component.literal(dirName + " — ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(blockName.copy().withStyle(isAir ? ChatFormatting.DARK_GRAY : ChatFormatting.WHITE));

                CableSideMode mode = this.menu.getSideMode(i);
                String modeDesc = switch (mode) {
                    case NORMAL -> "Normal (Storage Bus / Passive)";
                    case EXTRACT -> "Extract (Pulls from block)";
                    case INSERT -> "Insert (Pushes to block)";
                    case DISABLED -> "Disabled (Disconnected)";
                };
                Component line2 = Component.literal("Mode: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(modeDesc).withStyle(mode.getColor()));

                Component line3 = Component.literal("Click to cycle mode").withStyle(ChatFormatting.DARK_GRAY);

                graphics.setComponentTooltipForNextFrame(this.font, List.of(line1, line2, line3), mouseX, mouseY);
                return;
            }
        }

        // 3. Filter Mode Toggle Tooltip at y: 52
        if (insideRect(mouseX, mouseY, x + 8, y + 52, 46, 12)) {
            boolean blacklist = this.menu.isBlacklist();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Filter Mode: " + (blacklist ? "Blacklist" : "Whitelist"))
                            .withStyle(blacklist ? ChatFormatting.RED : ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.literal(blacklist ? "Transfer all items EXCEPT those in filter slots." : "Only transfer items matching filter slots.")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle filter mode").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 4. Match NBT Tooltip at y: 52
        if (insideRect(mouseX, mouseY, x + 58, y + 52, 36, 12)) {
            boolean nbt = this.menu.isMatchNbt();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("NBT / Components: " + (nbt ? "Strict" : "Any"))
                            .withStyle(nbt ? ChatFormatting.AQUA : ChatFormatting.GRAY, ChatFormatting.BOLD),
                    Component.literal(nbt ? "Requires exact item components and NBT data." : "Matches base item ID regardless of components/durability.")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 5. Match Tag Tooltip at y: 52
        if (insideRect(mouseX, mouseY, x + 98, y + 52, 34, 12)) {
            boolean tag = this.menu.isMatchTag();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Tag Matching: " + (tag ? "Enabled" : "Disabled"))
                            .withStyle(tag ? ChatFormatting.GREEN : ChatFormatting.GRAY, ChatFormatting.BOLD),
                    Component.literal("Matches items sharing any tag (#c:, #minecraft:) with filter items.")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 6. Routing Tooltip at y: 52
        if (insideRect(mouseX, mouseY, x + 136, y + 52, 32, 12)) {
            boolean rr = this.menu.isRoundRobin();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Routing Mode: " + (rr ? "Round-Robin" : "Nearest-First"))
                            .withStyle(rr ? ChatFormatting.GOLD : ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal(rr ? "Distributes items evenly across all connected destination inventories." : "Always pushes to the closest connected inventory first.")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 7. Ghost Filter Slot Tooltips at y: 67
        for (int i = 0; i < 9; i++) {
            Slot slot = this.menu.slots.get(i);
            int sx = x + slot.x;
            int sy = y + slot.y;
            if (insideRect(mouseX, mouseY, sx, sy, 16, 16)) {
                if (!slot.hasItem()) {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.literal("Ghost Filter Slot").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                            Component.literal("Click with an item to filter").withStyle(ChatFormatting.GRAY),
                            Component.literal("Items are ghost filters and not consumed").withStyle(ChatFormatting.DARK_GRAY)
                    ), mouseX, mouseY);
                }
                return;
            }
        }

        // 8. Upgrade Slot Tooltips at y: 89
        if (insideRect(mouseX, mouseY, x + 134, y + 89, 18, 18)) {
            Slot slot = this.menu.slots.get(9);
            if (!slot.hasItem()) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Upgrade Slot: Speed").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Reduces conduit tick interval for item & fluid transport.").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
        } else if (insideRect(mouseX, mouseY, x + 152, y + 89, 18, 18)) {
            Slot slot = this.menu.slots.get(10);
            if (!slot.hasItem()) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Upgrade Slot: Stack").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                        Component.literal("Boosts maximum items and fluid moved per operation.").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int x = this.leftPos;
        int y = this.topPos;
        int faceIdx = this.menu.getFace().get3DDataValue();

        // Toggle Items (x: 8, w: 52, h: 13)
        if (insideRect(event.x(), event.y(), x + 8, y + 22, 52, 13)) {
            ClientPacketDistributor.sendToServer(new UniversalCableConfigPayload(this.menu.getCablePos(), 10, 0, faceIdx));
            return true;
        }

        // Toggle Fluids (x: 62, w: 52, h: 13)
        if (insideRect(event.x(), event.y(), x + 62, y + 22, 52, 13)) {
            ClientPacketDistributor.sendToServer(new UniversalCableConfigPayload(this.menu.getCablePos(), 11, 0, faceIdx));
            return true;
        }

        // Toggle Power (x: 116, w: 52, h: 13)
        if (insideRect(event.x(), event.y(), x + 116, y + 22, 52, 13)) {
            ClientPacketDistributor.sendToServer(new UniversalCableConfigPayload(this.menu.getCablePos(), 12, 0, faceIdx));
            return true;
        }

        // Cycle 6 side modes
        for (int i = 0; i < 6; i++) {
            int pillX = x + 8 + i * 27;
            if (insideRect(event.x(), event.y(), pillX, y + 37, 25, 12)) {
                ClientPacketDistributor.sendToServer(new UniversalCableConfigPayload(this.menu.getCablePos(), i, -1, faceIdx));
                return true;
            }
        }

        // Toggle Blacklist / Whitelist (x: 8, w: 46)
        if (insideRect(event.x(), event.y(), x + 8, y + 52, 46, 12)) {
            ClientPacketDistributor.sendToServer(new UniversalCableConfigPayload(this.menu.getCablePos(), 13, 0, faceIdx));
            return true;
        }

        // Toggle Match NBT (x: 58, w: 36)
        if (insideRect(event.x(), event.y(), x + 58, y + 52, 36, 12)) {
            ClientPacketDistributor.sendToServer(new UniversalCableConfigPayload(this.menu.getCablePos(), 14, 0, faceIdx));
            return true;
        }

        // Toggle Match Tag (x: 98, w: 34)
        if (insideRect(event.x(), event.y(), x + 98, y + 52, 34, 12)) {
            ClientPacketDistributor.sendToServer(new UniversalCableConfigPayload(this.menu.getCablePos(), 15, 0, faceIdx));
            return true;
        }

        // Toggle Round-Robin (x: 136, w: 32)
        if (insideRect(event.x(), event.y(), x + 136, y + 52, 32, 12)) {
            ClientPacketDistributor.sendToServer(new UniversalCableConfigPayload(this.menu.getCablePos(), 16, 0, faceIdx));
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    private static String formatFaceName(Direction face) {
        if (face == null) return "North";
        String name = face.getName();
        return name.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + name.substring(1);
    }

    private void drawChannelPill(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int px, int py, int pw, int ph, String label, boolean on, int activeColor) {
        boolean hover = insideRect(mouseX, mouseY, px, py, pw, ph);
        int bg = on ? (hover ? 0xFF1E3828 : 0xFF14241B) : (hover ? 0xFF381E1E : 0xFF241414);
        int border = on ? activeColor : 0xFF883333;
        graphics.fill(px, py, px + pw, py + ph, bg);
        drawBoxOutline(graphics, px, py, pw, ph, border);
        String text = label + (on ? " [ON]" : " [OFF]");
        int textColor = on ? activeColor : 0xFFAAAAAA;

        float scale = 0.9f;
        int textWidth = this.font.width(text);
        float scaledWidth = textWidth * scale;
        float textX = px + (pw - scaledWidth) / 2.0f;
        float textY = py + (ph - 9.0f * scale) / 2.0f + 0.5f;

        graphics.pose().pushMatrix();
        graphics.pose().translate(textX, textY);
        graphics.pose().scale(scale, scale);
        graphics.text(this.font, text, 0, 0, textColor, false);
        graphics.pose().popMatrix();
    }

    private void drawSidePill(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int px, int py, int pw, int ph, String sideLetter, CableSideMode mode) {
        boolean hover = insideRect(mouseX, mouseY, px, py, pw, ph);
        int color = switch (mode) {
            case NORMAL -> 0xFFFFFFFF;
            case EXTRACT -> 0xFFFFB000;
            case INSERT -> 0xFF00E5FF;
            case DISABLED -> 0xFFFF4444;
        };
        int bg = hover ? 0xFF2A3442 : 0xFF1E242C;
        graphics.fill(px, py, px + pw, py + ph, bg);
        drawBoxOutline(graphics, px, py, pw, ph, color);
        drawFlatCenteredText(graphics, sideLetter + ":" + mode.name().substring(0, 1), px + pw / 2, py + 2, color);
    }

    private void drawFilterToggle(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int px, int py, int pw, int ph, boolean blacklist) {
        boolean hover = insideRect(mouseX, mouseY, px, py, pw, ph);
        int bg = blacklist ? (hover ? 0xFF4A1818 : 0xFF301212) : (hover ? 0xFF1E4630 : 0xFF143022);
        int border = blacklist ? 0xFFE74C3C : 0xFF2ECC71;
        graphics.fill(px, py, px + pw, py + ph, bg);
        drawBoxOutline(graphics, px, py, pw, ph, border);
        drawFlatCenteredText(graphics, blacklist ? "Black" : "White", px + pw / 2, py + 2, border);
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

    private void drawTechSlot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, 0xFF1E232A);
        graphics.fill(x, y, x + 18, y + 1, 0xFF121519);
        graphics.fill(x, y, x + 1, y + 18, 0xFF121519);
        graphics.fill(x + 1, y + 17, x + 18, y + 18, 0xFF3A4450);
        graphics.fill(x + 17, y + 1, x + 18, y + 18, 0xFF3A4450);
        graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF252C34);
    }

    private void drawBoxOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void drawFlatText(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        graphics.text(this.font, text, x, y, color, false);
    }

    private void drawFlatCenteredText(GuiGraphicsExtractor graphics, String text, int centerX, int y, int color) {
        int width = this.font.width(text);
        graphics.text(this.font, text, centerX - (width / 2), y, color, false);
    }
}
