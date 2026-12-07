package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.menu.SteamTurbineMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

public class SteamTurbineScreen extends AbstractContainerScreen<SteamTurbineMenu> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/nuclear_reactor.png");

    private Button excessModeBtn;

    public SteamTurbineScreen(SteamTurbineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
    }

    @Override
    protected void init() {
        super.init();
        this.excessModeBtn = Button.builder(Component.literal("Throttle"), btn -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameMode != null) {
                mc.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
            }
        }).bounds(this.leftPos + 112, this.topPos + 62, 56, 14).build();
        this.addRenderableWidget(this.excessModeBtn);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.excessModeBtn != null) {
            this.excessModeBtn.setMessage(Component.literal(
                    menu.getExcessMode() == SteamTurbineControllerBlockEntity.EXCESS_VENT ? "Vent" : "Throttle"));
        }
        int x = this.leftPos;
        int y = this.topPos;

        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        graphics.fill(x + 3, y + 2, x + this.imageWidth - 3, y + 4, 0xFF38BDF8);
        // Cover reactor item slot cutouts cleanly
        graphics.fill(x + 48, y + 18, x + 166, y + 68, 0xFF1A2029);

        // Energy Bar
        int ex = x + 8, ey = y + 18, ew = 12, eh = 48;
        graphics.fill(ex, ey, ex + ew, ey + eh, 0xFF1A1214);
        float eRatio = Math.clamp((float) menu.getEnergy() / (float) Math.max(1L, menu.getMaxEnergy()), 0.0F, 1.0F);
        int eFill = Math.round(eh * eRatio);
        if (eFill > 0) {
            graphics.fill(ex, ey + (eh - eFill), ex + ew, ey + eh, 0xFFB81E1E);
        }

        // Steam Bar
        int sx = x + 24, sy = y + 18, sw = 12, sh = 48;
        graphics.fill(sx, sy, sx + sw, sy + sh, 0xFF101920);
        float sRatio = Math.clamp((float) menu.getSteam() / (float) SteamTurbineControllerBlockEntity.STEAM_CAPACITY, 0.0F, 1.0F);
        int sFill = Math.round(sh * sRatio);
        if (sFill > 0) {
            graphics.fill(sx, sy + (sh - sFill), sx + sw, sy + sh, 0xFFDCEEF8);
        }

        // Condensate Bar
        int cx = x + 38, cy = y + 18, cw = 8, ch = 48;
        graphics.fill(cx, cy, cx + cw, cy + ch, 0xFF101920);
        float cRatio = Math.clamp((float) menu.getCondensate() / (float) SteamTurbineControllerBlockEntity.CONDENSATE_CAPACITY, 0.0F, 1.0F);
        int cFill = Math.round(ch * cRatio);
        if (cFill > 0) {
            graphics.fill(cx, cy + (ch - cFill), cx + cw, cy + ch, 0xFF1A6C8F);
        }

        // Telemetry Readout inside panel
        String statusStr = menu.isFormed()
                ? (menu.getSizeX() + "x" + menu.getSizeY() + "x" + menu.getSizeZ() + " (" + menu.getRotorStages() + " Stg)")
                : "INCOMPLETE";
        graphics.text(this.font, statusStr, x + 52, y + 21, menu.isFormed() ? 0xFF38BDF8 : 0xFFEF4444, false);
        graphics.text(this.font, String.format(Locale.US, "RPM: %,d / %,d", menu.getRpm(), SteamTurbineControllerBlockEntity.MAX_RPM),
                x + 52, y + 32, 0xFFFBBF24, false);
        graphics.text(this.font, String.format(Locale.US, "+%,d FE/t", menu.getActiveGeneration()),
                x + 52, y + 43, 0xFF4ADE80, false);
        graphics.text(this.font, String.format(Locale.US, "Flow: %,d / %,d mB/t", menu.getSteamFlow(), menu.getMaxSteamFlow()),
                x + 52, y + 54, 0xFFE2E8F0, false);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF404040, false);
        graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.extractTooltip(graphics, mouseX, mouseY);
    }
}
