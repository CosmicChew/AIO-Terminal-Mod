package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.item.FluidDiskDriveItem;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.menu.DriveBayMenu;
import com.cosmicchew.terminalmod.network.DriveBayPriorityPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class DriveBayScreen extends AbstractContainerScreen<DriveBayMenu> {

    public DriveBayScreen(DriveBayMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 186);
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

        // 1. Tech Chassis Outer Frame & Background
        drawMainChassis(graphics, x, y, w, h);

        // 2. Header Status Line
        // Title: "DRIVE BAY"
        drawFlatText(graphics, "DRIVE BAY", x + 8, y + 8, 0xFF00E5FF);

        // Active Drive Count
        int activeCount = this.menu.getActiveDriveCount();
        int countCol = (activeCount > 0) ? 0xFFFFA000 : 0xFF7F8C8D;
        drawFlatText(graphics, "Drives: " + activeCount + "/16", x + 68, y + 8, countCol);

        // Network Status Badge
        boolean isLinked = this.menu.isLinked();
        if (isLinked) {
            drawFlatText(graphics, "● LINKED", x + 128, y + 8, 0xFF2ECC71);
        } else {
            drawFlatText(graphics, "○ OFFLINE", x + 124, y + 8, 0xFF7F8C8D);
        }

        // Top Divider
        drawGroove(graphics, x + 6, y + 19, w - 12);

        // 3. Left Panel Controls: Priority
        drawFlatCenteredText(graphics, "PRIORITY", x + 27, y + 34, 0xFF8899A6);

        // [-] Button at x + 8, y + 46 (w: 14, h: 14)
        boolean minusHover = insideRect(mouseX, mouseY, x + 8, y + 46, 14, 14);
        graphics.fill(x + 8, y + 46, x + 22, y + 60, minusHover ? 0xFF222C36 : 0xFF182028);
        drawBoxOutline(graphics, x + 8, y + 46, 14, 14, minusHover ? 0xFF00E5FF : 0xFF3A4450);
        drawFlatCenteredText(graphics, "-", x + 15, y + 49, minusHover ? 0xFFFFFFFF : 0xFF00E5FF);

        // Priority Value (centered between buttons)
        int priority = this.menu.getPriority();
        int priColor = (priority > 0) ? 0xFF2ECC71 : (priority < 0 ? 0xFFE74C3C : 0xFFFFFFFF);
        drawFlatCenteredText(graphics, String.valueOf(priority), x + 27, y + 49, priColor);

        // [+] Button at x + 32, y + 46 (w: 14, h: 14)
        boolean plusHover = insideRect(mouseX, mouseY, x + 32, y + 46, 14, 14);
        graphics.fill(x + 32, y + 46, x + 46, y + 60, plusHover ? 0xFF222C36 : 0xFF182028);
        drawBoxOutline(graphics, x + 32, y + 46, 14, 14, plusHover ? 0xFF00E5FF : 0xFF3A4450);
        drawFlatCenteredText(graphics, "+", x + 39, y + 49, plusHover ? 0xFFFFFFFF : 0xFF00E5FF);

        drawFlatCenteredText(graphics, "Highest fills", x + 27, y + 66, 0xFF5D6D7E);
        drawFlatCenteredText(graphics, "first", x + 27, y + 75, 0xFF5D6D7E);

        // 4. Center 4x4 Grid of Drive Slots (x = 52 + col * 18, y = 24 + row * 18)
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                int slotX = x + 52 + col * 18;
                int slotY = y + 24 + row * 18;
                drawTechSlot(graphics, slotX, slotY);

                int slotIdx = row * 4 + col;
                ItemStack inSlot = this.menu.getSlot(slotIdx).getItem();
                if (!inSlot.isEmpty()) {
                    // Twinkling activity LED (cyan for item drive, amber for fluid drive, gold for power bank drive)
                    long phase = (System.currentTimeMillis() / 180L + slotIdx * 3L) % 6L;
                    boolean bright = phase != 0L;
                    int ledColor = (inSlot.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem)
                            ? (bright ? 0xFFFFD700 : 0xFF7A6500)
                            : (inSlot.getItem() instanceof FluidDiskDriveItem
                                    ? (bright ? 0xFFFFA000 : 0xFF7A4D00)
                                    : (bright ? 0xFF00E5FF : 0xFF005C6B));
                    graphics.fill(slotX + 1, slotY + 1, slotX + 3, slotY + 3, ledColor);
                }
            }
        }

        // 5. Right Panel Summary
        drawFlatCenteredText(graphics, "RACK", x + 150, y + 34, 0xFF8899A6);
        drawFlatCenteredText(graphics, "16 BAYS", x + 150, y + 49, 0xFF00E5FF);
        drawFlatCenteredText(graphics, "Unified", x + 150, y + 66, 0xFF5D6D7E);
        drawFlatCenteredText(graphics, "Storage", x + 150, y + 75, 0xFF5D6D7E);

        // Divider above player inventory
        drawGroove(graphics, x + 6, y + 98, w - 12);

        // 6. Player Inventory & Hotbar Slots
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                drawTechSlot(graphics, x + 8 + c * 18, y + 104 + r * 18);
            }
        }
        graphics.fill(x + 8, y + 159, x + 170, y + 160, 0xFF3A4450);
        for (int c = 0; c < 9; c++) {
            drawTechSlot(graphics, x + 8 + c * 18, y + 162);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Player inventory label
        graphics.text(this.font, this.playerInventoryTitle, 8, 97, 0xFF8899A6, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int x = this.leftPos;
        int y = this.topPos;

        // [-] Button Click (x + 8, y + 46, 14, 14)
        if (insideRect(mouseX, mouseY, x + 8, y + 46, 14, 14)) {
            int delta = hasShiftDown() ? 5 : 1;
            int newPri = Math.max(-99, this.menu.getPriority() - delta);
            this.menu.setPriorityClient(newPri);
            ClientPacketDistributor.sendToServer(new DriveBayPriorityPayload(this.menu.getBlockPos(), newPri));
            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 0.9F));
            return true;
        }

        // [+] Button Click (x + 32, y + 46, 14, 14)
        if (insideRect(mouseX, mouseY, x + 32, y + 46, 14, 14)) {
            int delta = hasShiftDown() ? 5 : 1;
            int newPri = Math.min(99, this.menu.getPriority() + delta);
            this.menu.setPriorityClient(newPri);
            ClientPacketDistributor.sendToServer(new DriveBayPriorityPayload(this.menu.getBlockPos(), newPri));
            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.1F));
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    private boolean hasShiftDown() {
        var window = Minecraft.getInstance().getWindow();
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    // --- Drawing Helpers ---

    private boolean insideRect(double mx, double my, int rx, int ry, int rw, int rh) {
        return mx >= rx && mx < rx + rw && my >= ry && my < ry + rh;
    }

    private void drawMainChassis(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        // Base dark metal slate fill
        graphics.fill(x, y, x + w, y + h, 0xFF141920);

        // Outer beveled border
        graphics.fill(x, y, x + w, y + 1, 0xFF3A4450);
        graphics.fill(x, y, x + 1, y + h, 0xFF3A4450);
        graphics.fill(x + w - 1, y, x + w, y + h, 0xFF0D1117);
        graphics.fill(x, y + h - 1, x + w, y + h, 0xFF0D1117);

        // Inner frame
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF2A3440);
        graphics.fill(x + 1, y + 1, x + 2, y + h - 1, 0xFF2A3440);
        graphics.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, 0xFF10141A);
        graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF10141A);
    }

    private void drawGroove(GuiGraphicsExtractor graphics, int x, int y, int len) {
        graphics.fill(x, y, x + len, y + 1, 0xFF0D1117);
        graphics.fill(x, y + 1, x + len, y + 2, 0xFF2A3440);
    }

    private void drawTechSlot(GuiGraphicsExtractor graphics, int x, int y) {
        // 18x18 recessed tech slot
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF0D1117);
        graphics.fill(x, y, x + 16, y + 16, 0xFF1A222B);
        graphics.fill(x, y, x + 16, y + 1, 0xFF0A0D11);
        graphics.fill(x, y, x + 1, y + 16, 0xFF0A0D11);
        graphics.fill(x + 15, y, x + 16, y + 16, 0xFF283442);
        graphics.fill(x, y + 15, x + 16, y + 16, 0xFF283442);
    }

    private void drawBoxOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void drawFlatText(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        graphics.text(this.font, Component.literal(text), x, y, color, false);
    }

    private void drawFlatCenteredText(GuiGraphicsExtractor graphics, String text, int cx, int y, int color) {
        int w = this.font.width(text);
        graphics.text(this.font, Component.literal(text), cx - w / 2, y, color, false);
    }
}
