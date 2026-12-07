package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.menu.AbstractTieredMachineMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Shared base screen for all 7 tiered processing machine families.
 * Renders the machine GUI texture, tier accent trim, FE energy bar, live animated fluid tanks,
 * animated progress arrow, and rich hover tooltips.
 */
public abstract class AbstractTieredMachineScreen<T extends AbstractTieredMachineMenu> extends AbstractContainerScreen<T> {
    protected static final Identifier BURN_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/furnace/burn_progress");

    protected static final int ENERGY_X = 8;
    protected static final int ENERGY_Y = 18;
    protected static final int ENERGY_W = 12;
    protected static final int ENERGY_H = 48;

    protected record TankWidget(int tankIndex, int relX, int relY, int width, int height, String label) {}

    private final Identifier guiTexture;
    private final int arrowRelX;
    private final int arrowRelY;
    private final List<TankWidget> tankWidgets;

    protected AbstractTieredMachineScreen(
            T menu,
            Inventory playerInventory,
            Component title,
            Identifier guiTexture,
            int arrowRelX,
            int arrowRelY,
            List<TankWidget> tankWidgets
    ) {
        super(menu, playerInventory, title, 176, 166);
        this.guiTexture = guiTexture;
        this.arrowRelX = arrowRelX;
        this.arrowRelY = arrowRelY;
        this.tankWidgets = tankWidgets;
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
        MachineTier tier = this.menu.getTier();

        // Base GUI texture
        graphics.blit(RenderPipelines.GUI_TEXTURED, guiTexture, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);

        // Tier-colored header trim bar
        graphics.fill(x + 3, y + 2, x + this.imageWidth - 3, y + 4, tier.getTrimColor());

        // Energy Bar
        int ex = x + ENERGY_X;
        int ey = y + ENERGY_Y;
        drawBoxOutline(graphics, ex - 1, ey - 1, ENERGY_W + 2, ENERGY_H + 2, 0xFF373737);
        graphics.fill(ex, ey, ex + ENERGY_W, ey + ENERGY_H, 0xFF1A1214);
        int filledEnergy = Math.round(ENERGY_H * this.menu.getEnergyRatio());
        if (filledEnergy > 0) {
            int fy = ey + (ENERGY_H - filledEnergy);
            graphics.fill(ex, fy, ex + ENERGY_W, ey + ENERGY_H, 0xFFB81E1E);
            graphics.fill(ex + 1, fy, ex + 3, ey + ENERGY_H, 0xFFFF6E6E);
            graphics.fill(ex + ENERGY_W - 2, fy, ex + ENERGY_W, ey + ENERGY_H, 0xFF700B0B);
            graphics.fill(ex, fy, ex + ENERGY_W, fy + 1, 0xFFFFB8B8);
        }

        // Fluid Tanks
        for (TankWidget tw : tankWidgets) {
            int cap = this.menu.getTankCapacity(tw.tankIndex);
            int tx = x + tw.relX;
            int ty = y + tw.relY;
            boolean isInputTank = tw.label.toLowerCase(java.util.Locale.ROOT).contains("input") || tw.label.toLowerCase(java.util.Locale.ROOT).contains("feedstock");
            int tankBorder = isInputTank ? 0xFF38BDF8 : 0xFFF59E0B;
            drawBoxOutline(graphics, tx - 1, ty - 1, tw.width + 2, tw.height + 2, tankBorder);
            graphics.fill(tx, ty, tx + tw.width, ty + tw.height, 0xFF14181F);

            FluidStack fs = this.menu.getFluidInTank(tw.tankIndex);
            if (!fs.isEmpty() && cap > 0) {
                float ratio = Math.clamp((float) fs.getAmount() / (float) cap, 0.0F, 1.0F);
                int filledH = Math.max(1, Math.round(tw.height * ratio));
                int topY = ty + (tw.height - filledH);
                TextureAtlasSprite sprite = FluidClientHelper.sprite(fs.getFluid());
                int tint = FluidClientHelper.tint(fs.getFluid());
                if (sprite != null) {
                    int remaining = filledH;
                    int curBottom = ty + tw.height;
                    while (remaining > 0) {
                        int segH = Math.min(16, remaining);
                        int drawY = curBottom - segH;
                        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, tx, drawY, tw.width, segH, tint);
                        curBottom -= segH;
                        remaining -= segH;
                    }
                } else {
                    graphics.fill(tx, topY, tx + tw.width, ty + tw.height, tint);
                }
            }

            // Tank graduation marks
            int q1 = ty + tw.height / 4;
            int q2 = ty + tw.height / 2;
            int q3 = ty + (tw.height * 3) / 4;
            graphics.fill(tx, q1, tx + 3, q1 + 1, 0x70FFFFFF);
            graphics.fill(tx, q2, tx + 5, q2 + 1, 0x99FFFFFF);
            graphics.fill(tx, q3, tx + 3, q3 + 1, 0x70FFFFFF);
        }

        // Color-coded Machine Item Slots (Cyan = Input, Amber = Output)
        int totalSlots = this.menu.getTotalMachineSlots();
        int inSlots = this.menu.getInputSlotCount();
        for (int i = 0; i < totalSlots && i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            int sx = x + s.x;
            int sy = y + s.y;
            boolean isInput = i < inSlots;
            int borderCol = isInput ? 0xFF38BDF8 : 0xFFF59E0B;
            int tintCol = isInput ? 0x2238BDF8 : 0x22F59E0B;
            drawBoxOutline(graphics, sx - 1, sy - 1, 18, 18, borderCol);
            graphics.fill(sx, sy, sx + 16, sy + 16, tintCol);
        }

        // Progress Arrow
        int ax = x + arrowRelX;
        int ay = y + arrowRelY;
        graphics.fill(ax, ay + 5, ax + 15, ay + 11, 0xFF282E36);
        for (int i = 0; i < 8; i++) {
            graphics.fill(ax + 15 + i, ay + 8 - i, ax + 16 + i, ay + 8 + i + 1, 0xFF282E36);
        }
        float progRatio = this.menu.getProgressRatio();
        if (progRatio > 0.0F) {
            int progressW = Math.round(progRatio * 24.0F);
            if (progressW > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BURN_PROGRESS_SPRITE, 24, 16, 0, 0, ax, ay, progressW, 16);
            }
        }

        renderTooltips(graphics, mouseX, mouseY, x, y, ex, ey, ax, ay, tier);
    }

    private void renderTooltips(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            int x,
            int y,
            int ex,
            int ey,
            int ax,
            int ay,
            MachineTier tier
    ) {
        // Energy Bar Tooltip
        if (insideRect(mouseX, mouseY, ex, ey, ENERGY_W, ENERGY_H)) {
            int activeFe = this.menu.getActiveFePerTick();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Energy Buffer (" + tier.getDisplayName() + ")").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal(String.format("%,d / %,d FE", this.menu.getEnergy(), this.menu.getMaxEnergy())).withStyle(ChatFormatting.WHITE),
                    Component.literal("Draw: " + (activeFe > 0 ? String.format("%,d FE/t", activeFe) : "Idle (Base " + tier.getFePerTick() + " FE/t)"))
                            .withStyle(activeFe > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                    Component.literal("Speed: " + String.format("%.0fx", tier.getSpeedMultiplier())).withStyle(tier.getChatColor())
            ), mouseX, mouseY);
            return;
        }

        // Fluid Tank Tooltips
        for (TankWidget tw : tankWidgets) {
            int cap = this.menu.getTankCapacity(tw.tankIndex);
            int tx = x + tw.relX;
            int ty = y + tw.relY;
            if (insideRect(mouseX, mouseY, tx, ty, tw.width, tw.height)) {
                FluidStack fs = this.menu.getFluidInTank(tw.tankIndex);
                if (fs.isEmpty()) {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.literal(tw.label).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                            Component.literal("Empty (0 / " + String.format("%,d", cap) + " mB)").withStyle(ChatFormatting.GRAY),
                            Component.literal("Right-click machine with a bucket or connect Fluid Pipes").withStyle(ChatFormatting.DARK_GRAY)
                    ), mouseX, mouseY);
                } else {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.literal(tw.label + ": ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                                    .append(fs.getHoverName().copy().withStyle(ChatFormatting.WHITE)),
                            Component.literal(String.format("%,d / %,d mB", fs.getAmount(), cap)).withStyle(ChatFormatting.YELLOW)
                    ), mouseX, mouseY);
                }
                return;
            }
        }

        // Empty Machine Item Slot Tooltips
        int totalSlots = this.menu.getTotalMachineSlots();
        int inSlots = this.menu.getInputSlotCount();
        for (int i = 0; i < totalSlots && i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            if (!s.hasItem() && insideRect(mouseX, mouseY, x + s.x, y + s.y, 16, 16)) {
                boolean isInput = i < inSlots;
                if (isInput) {
                    String label = inSlots > 1 ? ("Item Input Slot " + (i + 1)) : "Item Input Slot";
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.literal(label).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                            Component.literal("Insert processing materials here or pipe in.").withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                } else {
                    int outIdx = i - inSlots + 1;
                    int outTotal = totalSlots - inSlots;
                    String label = outTotal > 1 ? ("Item Output Slot " + outIdx) : "Item Output Slot";
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.literal(label).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                            Component.literal("Processed products appear here (pipe out).").withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                }
                return;
            }
        }

        // Progress Arrow Tooltip
        if (insideRect(mouseX, mouseY, ax, ay, 24, 16)) {
            int prog = this.menu.getProgress();
            int max = this.menu.getMaxProgress();
            int pct = max > 0 ? (prog * 100 / max) : 0;
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(tier.getDisplayName() + " Processing (" + String.format("%.0fx", tier.getSpeedMultiplier()) + ")")
                            .withStyle(tier.getChatColor(), ChatFormatting.BOLD),
                    Component.literal("Progress: " + pct + "% (" + prog + "/" + max + " ticks)").withStyle(ChatFormatting.WHITE),
                    Component.literal("Click to view recipes in JEI").withStyle(ChatFormatting.DARK_AQUA)
            ), mouseX, mouseY);
        }
    }

    protected static boolean insideRect(int mouseX, int mouseY, int rx, int ry, int rw, int rh) {
        return mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh;
    }

    protected static void drawBoxOutline(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh, int color) {
        graphics.fill(bx, by, bx + bw, by + 1, color);
        graphics.fill(bx, by + bh - 1, bx + bw, by + bh, color);
        graphics.fill(bx, by, bx + 1, by + bh, color);
        graphics.fill(bx + bw - 1, by, bx + bw, by + bh, color);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 8, 6, 0xFF383838, false);
        graphics.text(this.font, this.playerInventoryTitle, 8, 74, 0xFF404040, false);
    }
}
