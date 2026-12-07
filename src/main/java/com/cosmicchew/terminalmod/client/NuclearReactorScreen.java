package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.menu.NuclearReactorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;
import java.util.Locale;

public class NuclearReactorScreen extends AbstractContainerScreen<NuclearReactorMenu> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/nuclear_reactor.png");

    private Button redstoneBtn;
    private Button scramModeBtn;
    private Button scramTriggerBtn;

    public NuclearReactorScreen(NuclearReactorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;

        this.redstoneBtn = Button.builder(Component.literal("RS"), btn -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameMode != null) {
                mc.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
            }
        }).bounds(this.leftPos + 152, this.topPos + 18, 16, 14).build();
        this.addRenderableWidget(this.redstoneBtn);

        this.scramModeBtn = Button.builder(Component.literal("AS"), btn -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameMode != null) {
                mc.gameMode.handleInventoryButtonClick(this.menu.containerId, 1);
            }
        }).bounds(this.leftPos + 152, this.topPos + 34, 16, 14).build();
        this.addRenderableWidget(this.scramModeBtn);

        this.scramTriggerBtn = Button.builder(Component.literal("SC"), btn -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameMode != null) {
                mc.gameMode.handleInventoryButtonClick(this.menu.containerId, 2);
            }
        }).bounds(this.leftPos + 152, this.topPos + 50, 16, 14).build();
        this.addRenderableWidget(this.scramTriggerBtn);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;
        MachineTier tier = this.menu.getTier();

        if (this.redstoneBtn != null) {
            String label = switch (this.menu.getRedstoneMode()) {
                case NuclearReactorBlockEntity.REDSTONE_HIGH -> "HI";
                case NuclearReactorBlockEntity.REDSTONE_LOW -> "LO";
                default -> "ON";
            };
            this.redstoneBtn.setMessage(Component.literal(label));
        }
        if (this.scramModeBtn != null) {
            String sLabel = switch (this.menu.getScramMode()) {
                case NuclearReactorBlockEntity.SCRAM_OVERHEAT -> "85";
                case NuclearReactorBlockEntity.SCRAM_LOW_COOLANT -> "10";
                default -> "NO";
            };
            this.scramModeBtn.setMessage(Component.literal(sLabel));
        }
        if (this.scramTriggerBtn != null) {
            this.scramTriggerBtn.setMessage(Component.literal(this.menu.isScrammed() ? "RST" : "SCR"));
        }

        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        graphics.fill(x + 3, y + 2, x + this.imageWidth - 3, y + 4, tier.getTrimColor());

        // 1. Energy Bar (8, 18, 12x48)
        int ex = x + 8, ey = y + 18, ew = 12, eh = 48;
        drawOutline(graphics, ex - 1, ey - 1, ew + 2, eh + 2, 0xFF373737);
        graphics.fill(ex, ey, ex + ew, ey + eh, 0xFF1A1214);
        float eRatio = Math.clamp((float) this.menu.getEnergy() / (float) Math.max(1, this.menu.getMaxEnergy()), 0.0F, 1.0F);
        int eFill = Math.round(eh * eRatio);
        if (eFill > 0) {
            int fy = ey + (eh - eFill);
            graphics.fill(ex, fy, ex + ew, ey + eh, 0xFFB81E1E);
            graphics.fill(ex + 1, fy, ex + 3, ey + eh, 0xFFFF6E6E);
            graphics.fill(ex, fy, ex + ew, fy + 1, 0xFFFFB8B8);
        }

        // 2. Heavy Water Coolant Tank (26, 18, 14x48)
        int cx = x + 26, cy = y + 18, cw = 14, ch = 48;
        drawOutline(graphics, cx - 1, cy - 1, cw + 2, ch + 2, 0xFF38BDF8);
        graphics.fill(cx, cy, cx + cw, cy + ch, 0xFF101920);
        int coolant = this.menu.getCoolant();
        if (coolant > 0) {
            float cRatio = Math.clamp((float) coolant / (float) NuclearReactorBlockEntity.COOLANT_CAPACITY, 0.0F, 1.0F);
            int cFill = Math.max(1, Math.round(ch * cRatio));
            TextureAtlasSprite sprite = FluidClientHelper.sprite(ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get());
            if (sprite != null) {
                int rem = cFill;
                int bot = cy + ch;
                while (rem > 0) {
                    int seg = Math.min(16, rem);
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, cx, bot - seg, cw, seg, 0xFFFFFFFF);
                    bot -= seg;
                    rem -= seg;
                }
            } else {
                graphics.fill(cx, cy + (ch - cFill), cx + cw, cy + ch, 0xFF1A6C8F);
            }
        }

        // 3. Temperature / Efficiency Bar (138, 18, 10x48)
        int tx = x + 138, ty = y + 18, tw = 10, th = 48;
        drawOutline(graphics, tx - 1, ty - 1, tw + 2, th + 2, 0xFF373737);
        graphics.fill(tx, ty, tx + tw, ty + th, 0xFF18181C);
        int temp = this.menu.getTemperature();
        float tRatio = Math.clamp(temp / 1000.0F, 0.0F, 1.0F);
        int tFill = Math.max(1, Math.round(th * tRatio));
        int tempColor = (temp >= 850) ? 0xFFFF3B2E : (temp >= 550 ? 0xFF42D66A : 0xFF3FA6E8);
        graphics.fill(tx, ty + (th - tFill), tx + tw, ty + th, tempColor);

        // 4. Fuel Burn Bar (76, 38, 34x10)
        int fx = x + 76, fy = y + 38, fw = 34, fh = 10;
        drawOutline(graphics, fx - 1, fy - 1, fw + 2, fh + 2, 0xFF373737);
        graphics.fill(fx, fy, fx + fw, fy + fh, 0xFF1A201A);
        int remFuel = this.menu.getFuelRemaining();
        if (remFuel > 0) {
            float fRatio = Math.clamp((float) remFuel / (float) this.menu.getFuelMax(), 0.0F, 1.0F);
            int fFill = Math.max(1, Math.round(fw * fRatio));
            int fColor = (this.menu.getStatus() == NuclearReactorBlockEntity.STATUS_OVERHEAT_THROTTLED) ? 0xFFE88A24 : 0xFF56E042;
            graphics.fill(fx, fy, fx + fFill, fy + fh, fColor);
        }

        // 4b. Color-coded Fuel Input (Cyan) & Depleted Output (Amber) Slots
        if (this.menu.slots.size() > NuclearReactorMenu.SLOT_DEPLETED) {
            Slot fuelSlot = this.menu.slots.get(NuclearReactorMenu.SLOT_FUEL);
            drawOutline(graphics, x + fuelSlot.x - 1, y + fuelSlot.y - 1, 18, 18, 0xFF38BDF8);
            graphics.fill(x + fuelSlot.x, y + fuelSlot.y, x + fuelSlot.x + 16, y + fuelSlot.y + 16, 0x2238BDF8);

            Slot depSlot = this.menu.slots.get(NuclearReactorMenu.SLOT_DEPLETED);
            drawOutline(graphics, x + depSlot.x - 1, y + depSlot.y - 1, 18, 18, 0xFFF59E0B);
            graphics.fill(x + depSlot.x, y + depSlot.y, x + depSlot.x + 16, y + depSlot.y + 16, 0x22F59E0B);
        }

        // 5. Status Line
        Component statusComp = switch (this.menu.getStatus()) {
            case NuclearReactorBlockEntity.STATUS_ACTIVE ->
                    Component.literal(String.format(Locale.US, "+%,d FE/t", this.menu.getActiveGeneration())).withStyle(ChatFormatting.GREEN);
            case NuclearReactorBlockEntity.STATUS_OVERHEAT_THROTTLED ->
                    Component.literal("THROTTLED (NO COOLANT)").withStyle(ChatFormatting.RED);
            case NuclearReactorBlockEntity.STATUS_REDSTONE_OFF ->
                    Component.literal("REDSTONE DISABLED").withStyle(ChatFormatting.YELLOW);
            case NuclearReactorBlockEntity.STATUS_OUTPUT_FULL ->
                    Component.literal("DEPLETED SLOT FULL").withStyle(ChatFormatting.GOLD);
            case NuclearReactorBlockEntity.STATUS_INCOMPLETE ->
                    Component.translatable("gui.aioterminalmod.reactor.status.incomplete").withStyle(ChatFormatting.RED);
            default -> Component.literal("IDLE").withStyle(ChatFormatting.GRAY);
        };
        int sw = this.font.width(statusComp);
        graphics.text(this.font, statusComp, x + 90 - sw / 2, y + 57, 0xFFFFFFFF, false);

        // Tooltips
        if (inside(mouseX, mouseY, ex, ey, ew, eh)) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Reactor Buffer (" + tier.getDisplayName() + ")").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal(String.format(Locale.US, "%,d / %,d FE", this.menu.getEnergy(), this.menu.getMaxEnergy())).withStyle(ChatFormatting.WHITE),
                    Component.literal(String.format(Locale.US, "Output: +%,d FE/t (Peak: %,d FE/t)",
                            this.menu.getActiveGeneration(), NuclearReactorBlockEntity.getPeakGeneration(tier))).withStyle(ChatFormatting.GREEN)
            ), mouseX, mouseY);
        } else if (inside(mouseX, mouseY, cx, cy, cw, ch)) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Heavy Water Coolant").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal(String.format(Locale.US, "%,d / %,d mB", coolant, NuclearReactorBlockEntity.COOLANT_CAPACITY)).withStyle(ChatFormatting.WHITE),
                    Component.literal("Usage: " + NuclearReactorBlockEntity.getCoolantPerTick(tier) + " mB/t while active").withStyle(ChatFormatting.GRAY),
                    Component.literal("Pipe Heavy Water in or right-click with a bucket").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (inside(mouseX, mouseY, tx, ty, tw, th)) {
            String tempState = (temp >= 850) ? "Overheat Throttled (Safe)" : (temp >= 550 ? "Optimal Efficiency (100%)" : "Cool / Standby");
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Core Temperature").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal((temp / 10) + " °C — " + tempState).withStyle(temp >= 850 ? ChatFormatting.RED : ChatFormatting.GREEN),
                    Component.literal("Safely throttles if coolant runs dry (No meltdown)").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (inside(mouseX, mouseY, fx, fy, fw, fh)) {
            int pct = (remFuel * 100) / this.menu.getFuelMax();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Uranium Fuel Rod").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.literal("Remaining: " + pct + "% (" + remFuel + " ticks)").withStyle(ChatFormatting.WHITE)
            ), mouseX, mouseY);
        } else if (inside(mouseX, mouseY, x + 152, y + 18, 16, 16)) {
            String rsText = switch (this.menu.getRedstoneMode()) {
                case NuclearReactorBlockEntity.REDSTONE_HIGH -> "Redstone HIGH (Runs when powered)";
                case NuclearReactorBlockEntity.REDSTONE_LOW -> "Redstone LOW (Runs when unpowered)";
                default -> "Redstone IGNORED (Always enabled)";
            };
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Redstone Control").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal(rsText).withStyle(ChatFormatting.WHITE),
                    Component.literal("Click to cycle mode").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (this.menu.slots.size() > NuclearReactorMenu.SLOT_DEPLETED) {
            Slot fuelSlot = this.menu.slots.get(NuclearReactorMenu.SLOT_FUEL);
            Slot depSlot = this.menu.slots.get(NuclearReactorMenu.SLOT_DEPLETED);
            if (!fuelSlot.hasItem() && inside(mouseX, mouseY, x + fuelSlot.x, y + fuelSlot.y, 16, 16)) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Fuel Input Slot").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Insert Uranium Fuel Rods here or pipe in.").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            } else if (!depSlot.hasItem() && inside(mouseX, mouseY, x + depSlot.x, y + depSlot.y, 16, 16)) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Depleted Fuel Output").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Component.literal("Spent fuel rods appear here (pipe out).").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
        }
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 8, 6, 0xFF383838, false);
        graphics.text(this.font, this.playerInventoryTitle, 8, 74, 0xFF404040, false);
    }
}
