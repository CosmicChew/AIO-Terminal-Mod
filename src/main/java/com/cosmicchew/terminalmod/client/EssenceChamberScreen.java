package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.menu.EssenceChamberMenu;
import com.cosmicchew.terminalmod.network.EssenceChamberCraftPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

public class EssenceChamberScreen extends AbstractContainerScreen<EssenceChamberMenu> {
    private static final Identifier GUI_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/essence_chamber.png");

    public EssenceChamberScreen(EssenceChamberMenu menu, Inventory playerInventory, Component title) {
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

        // Draw Craft Button at (x + 36, y + 57, w: 50, h: 14)
        int btnX = x + 36;
        int btnY = y + 57;
        int btnW = 50;
        int btnH = 14;
        boolean hovered = mouseX >= btnX && mouseX < btnX + btnW && mouseY >= btnY && mouseY < btnY + btnH;

        int xpCost = ServerConfig.getEssenceChamberXpCost();
        boolean hasXp = this.minecraft != null && this.minecraft.player != null &&
                (this.minecraft.player.isCreative() || this.minecraft.player.experienceLevel >= xpCost);

        int bgColor = hovered ? (hasXp ? 0xFF00B4D8 : 0xFF7F8C8D) : (hasXp ? 0xFF0077B6 : 0xFF34495E);
        int borderColor = hovered ? 0xFF00E5FF : 0xFF2A3644;
        graphics.fill(btnX, btnY, btnX + btnW, btnY + btnH, bgColor);
        graphics.fill(btnX, btnY, btnX + btnW, btnY + 1, borderColor);
        graphics.fill(btnX, btnY + btnH - 1, btnX + btnW, btnY + btnH, borderColor);
        graphics.fill(btnX, btnY, btnX + 1, btnY + btnH, borderColor);
        graphics.fill(btnX + btnW - 1, btnY, btnX + btnW, btnY + btnH, borderColor);

        int textColor = hasXp ? 0xFFFFFFFF : 0xFFE74C3C;
        graphics.text(this.font, Component.literal("CRAFT"), btnX + 11, btnY + 3, textColor, true);

        // Display XP Cost text next to craft button: (x + 92, y + 60)
        String xpText = xpCost > 0 ? (xpCost + " XP Lvls") : "FREE";
        graphics.text(this.font, Component.literal(xpText), x + 92, y + 60, hasXp ? 0xFF2ECC71 : 0xFFE74C3C, true);

        // Tooltip for craft button
        if (hovered) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Synthesize Mob Core").withStyle(net.minecraft.ChatFormatting.GOLD),
                    Component.literal("• Requires: 64x Essence + 10x Matching Drop").withStyle(net.minecraft.ChatFormatting.GRAY),
                    Component.literal("• XP Cost: " + xpCost + " Levels").withStyle(net.minecraft.ChatFormatting.GREEN)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 8, 6, 0xFF00E5FF, false);
        graphics.text(this.font, this.playerInventoryTitle, 8, this.imageHeight - 94, 0xFF888888, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();

        if (button == 0) {
            int btnX = this.leftPos + 36;
            int btnY = this.topPos + 57;
            int btnW = 50;
            int btnH = 14;
            if (mouseX >= btnX && mouseX < btnX + btnW && mouseY >= btnY && mouseY < btnY + btnH) {
                ClientPacketDistributor.sendToServer(new EssenceChamberCraftPayload(this.menu.containerId));
                if (this.minecraft != null && this.minecraft.getSoundManager() != null) {
                    this.minecraft.getSoundManager().play(
                            net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F
                            )
                    );
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
