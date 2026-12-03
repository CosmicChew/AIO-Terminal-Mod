package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.entity.PipeMode;
import com.cosmicchew.terminalmod.menu.FluidPipeMenu;
import com.cosmicchew.terminalmod.network.PipeConfigPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

public class FluidPipeScreen extends AbstractContainerScreen<FluidPipeMenu> {

    public FluidPipeScreen(FluidPipeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 216, 166);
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
        drawFlatCenteredText(graphics, "Fluid Pipe Configuration (" + faceName + ")", x + w / 2, y + 7, 0xFFFFFFFF);

        // Groove Divider
        drawGroove(graphics, x + 6, y + 20, w - 12);

        // Row 1: Mode Button (x: 8, y: 24, w: 64, h: 16)
        boolean modeHover = insideRect(mouseX, mouseY, x + 8, y + 24, 64, 16);
        PipeMode mode = this.menu.getMode();
        int modeBg = switch (mode) {
            case EXTRACT -> modeHover ? 0xFF1E4630 : 0xFF143022;
            case REQUEST -> modeHover ? 0xFF1B3D4A : 0xFF122832;
            case PASSIVE -> modeHover ? 0xFF353E4A : 0xFF222C38;
        };
        int modeBorder = switch (mode) {
            case EXTRACT -> 0xFF2ECC71;
            case REQUEST -> 0xFF00E5FF;
            case PASSIVE -> 0xFFBBC7D4;
        };
        graphics.fill(x + 8, y + 24, x + 72, y + 40, modeBg);
        drawBoxOutline(graphics, x + 8, y + 24, 64, 16, modeBorder);
        drawFlatCenteredText(graphics, formatModeLabel(mode), x + 40, y + 28, modeBorder);

        // Row 1: Fluid Filter Slot / Button (x: 76, y: 24, w: 74, h: 16)
        Fluid filterFluid = this.menu.getFilterFluid();
        String fluidName = (filterFluid == Fluids.EMPTY) ? "Any Fluid" : BuiltInRegistries.FLUID.getKey(filterFluid).getPath();
        boolean filterHover = insideRect(mouseX, mouseY, x + 76, y + 24, 74, 16);
        int filterBg = (filterFluid == Fluids.EMPTY) ? (filterHover ? 0xFF353E4A : 0xFF222C38) : (filterHover ? 0xFF1B3D4A : 0xFF122832);
        int filterBorder = (filterFluid == Fluids.EMPTY) ? (filterHover ? 0xFF687482 : 0xFF3A4450) : 0xFF00E5FF;
        graphics.fill(x + 76, y + 24, x + 150, y + 40, filterBg);
        drawBoxOutline(graphics, x + 76, y + 24, 74, 16, filterBorder);
        drawFlatCenteredText(graphics, fluidName, x + 113, y + 28, (filterFluid == Fluids.EMPTY) ? 0xFF8899A6 : 0xFF00E5FF);

        // Row 1: Routing Mode Toggle: Nearest vs Round-Robin (x: 154, y: 24, w: 54, h: 16)
        boolean rr = this.menu.isRoundRobin();
        boolean rrHover = insideRect(mouseX, mouseY, x + 154, y + 24, 54, 16);
        int rrBg = rr ? (rrHover ? 0xFF3D2A18 : 0xFF2A1C10) : (rrHover ? 0xFF1B3D4A : 0xFF122832);
        int rrBorder = rr ? 0xFFFFB000 : 0xFF00E5FF;
        graphics.fill(x + 154, y + 24, x + 208, y + 40, rrBg);
        drawBoxOutline(graphics, x + 154, y + 24, 54, 16, rrBorder);
        drawFlatCenteredText(graphics, rr ? "Round-Robin" : "Nearest", x + 181, y + 28, rrBorder);

        // Groove Divider
        drawGroove(graphics, x + 6, y + 43, w - 12);

        // Row 2: Transfer Rate Section
        String label = "Transfer Rate:";
        int labelX = x + 8;
        int labelY = y + 47;
        drawFlatText(graphics, label, labelX, labelY, 0xFF8899A6);
        int leftLabelEnd = labelX + this.font.width(label);

        int rate = this.menu.getTransferAmount();
        String rateText = rate + " mB (" + (rate / 1000.0f) + " B)";
        int textWidth = this.font.width(rateText);
        int rightValueStart = x + w - 8 - textWidth;

        if (leftLabelEnd + 6 > rightValueStart) {
            int availableWidth = (x + w - 8) - (leftLabelEnd + 6);
            float scale = Math.max(0.6f, Math.min(1.0f, (float) availableWidth / textWidth));
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) (x + w - 8), (float) labelY);
            graphics.pose().scale(scale, scale);
            graphics.text(this.font, rateText, -textWidth, 0, 0xFF00E5FF, false);
            graphics.pose().popMatrix();
        } else {
            drawFlatText(graphics, rateText, rightValueStart, labelY, 0xFF00E5FF);
        }

        // Rate buttons at y: 57, h: 13
        drawRateButton(graphics, mouseX, mouseY, x + 8, y + 57, 47, 13, "-100", 0xFFFFFFFF);
        drawRateButton(graphics, mouseX, mouseY, x + 59, y + 57, 47, 13, "+100", 0xFFFFFFFF);
        drawRateButton(graphics, mouseX, mouseY, x + 110, y + 57, 47, 13, "1000mB", 0xFF00E5FF);
        drawRateButton(graphics, mouseX, mouseY, x + 161, y + 57, 47, 13, "MAX", 0xFF2ECC71);

        // Groove Divider
        drawGroove(graphics, x + 6, y + 73, w - 12);

        // Player Inventory Section - Centered symmetrically (left padding 27px)
        int invX = x + 27;
        drawFlatText(graphics, "Inventory", invX, y + 75, 0xFF8899A6);

        // Upgrades label on right side
        drawFlatText(graphics, "Upgrades", x + 185, y + 75, 0xFF8899A6);

        // Render crisp 18x18 recessed slot frames for all slots
        for (Slot slot : this.menu.slots) {
            drawTechSlot(graphics, x + slot.x - 1, y + slot.y - 1);
        }

        // Upgrade slot ghost hints when empty
        Slot speedSlot = this.menu.slots.get(0);
        if (!speedSlot.hasItem()) {
            drawFlatCenteredText(graphics, "S", x + speedSlot.x + 8, y + speedSlot.y + 4, 0xFF00A2B4);
        }
        Slot stackSlot = this.menu.slots.get(1);
        if (!stackSlot.hasItem()) {
            drawFlatCenteredText(graphics, "+", x + stackSlot.x + 8, y + stackSlot.y + 4, 0xFF279654);
        }

        // Hotbar separator
        graphics.fill(invX, y + 139, invX + 162, y + 140, 0xFF3A4450);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Suppress default container labels
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);

        int x = this.leftPos;
        int y = this.topPos;

        if (insideRect(mouseX, mouseY, x + 8, y + 24, 64, 16)) {
            PipeMode mode = this.menu.getMode();
            String faceName = formatFaceName(this.menu.getFace());
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(faceName + " Face Mode: " + formatModeLabel(mode)).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("NORMAL: Passive pass-through connection.").withStyle(ChatFormatting.GRAY),
                    Component.literal("EXTRACT: Pulls fluid from this face into connected destinations.").withStyle(ChatFormatting.GRAY),
                    Component.literal("REQUEST: Pulls matching fluid from network into this face until full.").withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to cycle mode").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 76, y + 24, 74, 16)) {
            Fluid filterFluid = this.menu.getFilterFluid();
            String fluidName = (filterFluid == Fluids.EMPTY) ? "Any Fluid" : BuiltInRegistries.FLUID.getKey(filterFluid).getPath();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Fluid Filter: " + fluidName).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("Left-click with a filled bucket to lock filter.").withStyle(ChatFormatting.GRAY),
                    Component.literal("Left-click with empty cursor to clear filter.").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 154, y + 24, 54, 16)) {
            boolean rr = this.menu.isRoundRobin();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Routing Mode: " + (rr ? "Round-Robin" : "Nearest-First"))
                            .withStyle(rr ? ChatFormatting.GOLD : ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal(rr ? "Distributes extracted fluid evenly across all connected tanks & generators." : "Always fills the closest connected fluid container first.")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to toggle").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 192, y + 84, 18, 18)) {
            Slot slot = this.menu.slots.get(0);
            if (!slot.hasItem()) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Upgrade Slot: Speed").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Insert Speed Upgrade cards to reduce transfer tick interval.").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
        } else if (insideRect(mouseX, mouseY, x + 192, y + 104, 18, 18)) {
            Slot slot = this.menu.slots.get(1);
            if (!slot.hasItem()) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Upgrade Slot: Stack").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                        Component.literal("Insert Stack Upgrade cards to boost fluid transfer volume.").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int x = this.leftPos;
        int y = this.topPos;

        // Mode toggle (x: 8, y: 24, w: 64, h: 16): Normal -> Extract -> Request -> Normal
        if (insideRect(event.x(), event.y(), x + 8, y + 24, 64, 16)) {
            PipeMode next = switch (this.menu.getMode()) {
                case PASSIVE -> PipeMode.EXTRACT;
                case EXTRACT -> PipeMode.REQUEST;
                case REQUEST -> PipeMode.PASSIVE;
            };
            this.menu.setMode(next);
            syncConfig();
            return true;
        }

        // Fluid filter click (x: 76, y: 24, w: 74, h: 16)
        if (insideRect(event.x(), event.y(), x + 76, y + 24, 74, 16)) {
            ItemStack carried = this.menu.getCarried();
            if (carried.isEmpty()) {
                this.menu.setFilterFluid(Fluids.EMPTY);
            } else {
                Fluid found = Fluids.EMPTY;
                var cap = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(carried.copyWithCount(1))
                        .getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM);
                if (cap != null) {
                    for (int i = 0; i < cap.size(); i++) {
                        var res = cap.getResource(i);
                        if (!res.isEmpty() && cap.getAmountAsLong(i) > 0) {
                            found = res.getFluid();
                            break;
                        }
                    }
                }
                if (found == Fluids.EMPTY) {
                    var fh = net.neoforged.neoforge.fluids.FluidUtil.getFluidHandler(carried.copyWithCount(1));
                    if (fh.isPresent()) {
                        var contained = fh.get().getFluidInTank(0);
                        if (!contained.isEmpty()) found = contained.getFluid();
                    }
                }
                if (found != Fluids.EMPTY) {
                    this.menu.setFilterFluid(found);
                }
            }
            syncConfig();
            return true;
        }

        // Routing toggle (x: 154, y: 24, w: 54, h: 16)
        if (insideRect(event.x(), event.y(), x + 154, y + 24, 54, 16)) {
            this.menu.setRoundRobin(!this.menu.isRoundRobin());
            syncConfig();
            return true;
        }

        // Decrement 100 mB
        if (insideRect(event.x(), event.y(), x + 8, y + 57, 47, 13)) {
            int delta = isShiftDown() ? 1000 : 100;
            this.menu.setTransferAmount(this.menu.getTransferAmount() - delta);
            syncConfig();
            return true;
        }

        // Increment 100 mB
        if (insideRect(event.x(), event.y(), x + 59, y + 57, 47, 13)) {
            int delta = isShiftDown() ? 1000 : 100;
            this.menu.setTransferAmount(this.menu.getTransferAmount() + delta);
            syncConfig();
            return true;
        }

        // 1000 mB preset
        if (insideRect(event.x(), event.y(), x + 110, y + 57, 47, 13)) {
            this.menu.setTransferAmount(1000);
            syncConfig();
            return true;
        }

        // MAX preset
        if (insideRect(event.x(), event.y(), x + 161, y + 57, 47, 13)) {
            this.menu.setTransferAmount(com.cosmicchew.terminalmod.config.ServerConfig.getFluidPipeTransferRate());
            syncConfig();
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    private void syncConfig() {
        Fluid filter = this.menu.getFilterFluid();
        String fluidKey = (filter == Fluids.EMPTY) ? "" : BuiltInRegistries.FLUID.getKey(filter).toString();
        ClientPacketDistributor.sendToServer(new PipeConfigPayload(
                this.menu.getPipePos(),
                this.menu.getMode().ordinal(),
                false,
                this.menu.getTransferAmount(),
                fluidKey,
                false,
                false,
                this.menu.isRoundRobin(),
                this.menu.getFace().get3DDataValue()
        ));
    }

    private static String formatModeLabel(PipeMode mode) {
        return switch (mode) {
            case PASSIVE -> "Normal";
            case EXTRACT -> "Extract";
            case REQUEST -> "Request";
        };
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
