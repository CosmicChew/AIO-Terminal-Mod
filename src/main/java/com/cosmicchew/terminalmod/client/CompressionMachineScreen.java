package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.CompressionMachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class CompressionMachineScreen extends AbstractContainerScreen<CompressionMachineMenu> {
    private static final Identifier GUI_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/compression_machine.png");

    public CompressionMachineScreen(CompressionMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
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

        graphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);

        // Progress indicator bar (x: 94, y: 38, w: 26, h: 12)
        int barX = x + 94;
        int barY = y + 38;
        int barW = 26;
        int barH = 12;

        float ratio = this.menu.getProgressRatio();
        int mode = this.menu.getActiveMode();
        boolean recharging = (mode == com.cosmicchew.terminalmod.block.entity.CompressionMachineBlockEntity.MODE_RECHARGE);
        if (ratio > 0f) {
            int fillW = (int) (ratio * barW);
            int primary = recharging ? 0xFF00D2FF : 0xFFFFA000;
            int highlight = recharging ? 0xFF99F0FF : 0xFFFFE082;
            graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, primary);
            graphics.fill(barX + fillW, barY + 1, barX + 1 + fillW, barY + barH - 1, highlight);
        }

        // Draw small status indicator text below arrow
        String status = ratio > 0f ? (recharging ? "Recharging..." : "Compressing...") : "Ready";
        int statusColor = ratio > 0f ? (recharging ? 0xFF00E5FF : 0xFFFFA000) : 0xFF7F8C8D;
        graphics.text(this.font, Component.literal(status), x + 82, y + 56, statusColor, false);

        // Progress bar tooltip
        if (mouseX >= barX && mouseX < barX + barW && mouseY >= barY && mouseY < barY + barH) {
            int pct = (int) (ratio * 100);
            int rechargeCost = com.cosmicchew.terminalmod.config.ServerConfig.getMobCanisterRechargeEssenceCost();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(recharging ? "Canister Essence Recharge" : "Hydraulic Compression")
                            .withStyle(recharging ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GOLD),
                    Component.literal("• Progress: " + pct + "%").withStyle(net.minecraft.ChatFormatting.AQUA),
                    Component.literal("• Compress: 1x Mob Core + 1x Empty Canister").withStyle(net.minecraft.ChatFormatting.GRAY),
                    Component.literal("• Recharge: Matching Mob Essence + Damaged Canister (" + rechargeCost + "x = 100%)").withStyle(net.minecraft.ChatFormatting.GREEN)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 8, 6, 0xFFFFA000, false);
        graphics.text(this.font, this.playerInventoryTitle, 8, this.imageHeight - 94, 0xFF888888, false);
    }
}
