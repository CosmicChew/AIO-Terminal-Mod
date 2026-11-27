package com.cosmicchew.terminalmod.client.gui;

import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public class GuidebookScreen extends Screen {
    public static void open() {
        open(null);
    }

    public static void open(@org.jspecify.annotations.Nullable Screen parentScreen) {
        Minecraft.getInstance().setScreen(new GuidebookScreen(parentScreen));
    }

    @org.jspecify.annotations.Nullable
    private final Screen parentScreen;

    private final int guiW = 340;
    private final int guiH = 220;
    private int guiLeft;
    private int guiTop;

    // Sidebar dimensions
    private int sideX;
    private int sideY;
    private final int sideW = 104;
    private int sideH;

    // Content panel dimensions
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;

    // Content viewport (scrollable & scissored)
    private int viewX;
    private int viewY;
    private int viewW;
    private int viewH;

    // Scrollbar dimensions
    private int sbX;
    private int sbY;
    private final int sbW = 5;
    private int sbH;

    private int selectedChapterIndex = 0;
    private double scrollAmount = 0.0;
    private double maxScroll = 0.0;
    private boolean isDraggingScrollbar = false;
    private ItemStack bookIcon = ItemStack.EMPTY;

    public GuidebookScreen() {
        this(null);
    }

    public GuidebookScreen(@org.jspecify.annotations.Nullable Screen parentScreen) {
        super(Component.translatable("gui.terminalmod.guidebook.title"));
        this.parentScreen = parentScreen;
    }

    @Override
    public void onClose() {
        if (this.parentScreen != null && this.minecraft != null) {
            this.minecraft.setScreen(this.parentScreen);
        } else {
            super.onClose();
        }
    }

    @Override
    protected void init() {
        super.init();
        this.guiLeft = (this.width - this.guiW) / 2;
        this.guiTop = (this.height - this.guiH) / 2;

        this.sideX = this.guiLeft + 6;
        this.sideY = this.guiTop + 28;
        this.sideH = this.guiH - 34;

        this.panelX = this.guiLeft + 114;
        this.panelY = this.guiTop + 28;
        this.panelW = this.guiW - 120;
        this.panelH = this.guiH - 34;

        this.viewX = this.panelX + 8;
        this.viewY = this.panelY + 30;
        this.viewW = this.panelW - 22;
        this.viewH = this.panelH - 36;

        this.sbX = this.panelX + this.panelW - 9;
        this.sbY = this.viewY;
        this.sbH = this.viewH;

        if (this.bookIcon.isEmpty()) {
            this.bookIcon = new ItemStack(ModItems.TERMINAL_GUIDEBOOK.get());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // 1. Main outer frame
        graphics.fill(this.guiLeft, this.guiTop, this.guiLeft + this.guiW, this.guiTop + this.guiH, 0xFA141820);
        drawOutline(graphics, this.guiLeft, this.guiTop, this.guiW, this.guiH, 0xFF2A3446);

        // Top cyan accent line
        graphics.fill(this.guiLeft + 1, this.guiTop + 1, this.guiLeft + this.guiW - 1, this.guiTop + 3, 0xFF00E5FF);

        // 2. Header bar
        graphics.fill(this.guiLeft + 1, this.guiTop + 3, this.guiLeft + this.guiW - 1, this.guiTop + 25, 0xFF11151D);
        graphics.fill(this.guiLeft + 1, this.guiTop + 25, this.guiLeft + this.guiW - 1, this.guiTop + 26, 0xFF2A3446);

        // Header book icon and title
        graphics.item(this.bookIcon, this.guiLeft + 6, this.guiTop + 5);
        graphics.text(this.font, Component.translatable("gui.terminalmod.guidebook.title"), this.guiLeft + 26, this.guiTop + 9, 0xFF00E5FF, false);

        // Close button '✕'
        int closeX = this.guiLeft + this.guiW - 20;
        int closeY = this.guiTop + 5;
        boolean closeHovered = insideRect(mouseX, mouseY, closeX, closeY, 15, 15);
        graphics.fill(closeX, closeY, closeX + 15, closeY + 15, closeHovered ? 0xFF882222 : 0xFF1E2430);
        drawOutline(graphics, closeX, closeY, 15, 15, closeHovered ? 0xFFFF4444 : 0xFF3A4458);
        graphics.centeredText(this.font, "✕", closeX + 8, closeY + 4, closeHovered ? 0xFFFFFFFF : 0xFFCCCCCC);

        // 3. Left Sidebar (Chapter list)
        graphics.fill(this.sideX, this.sideY, this.sideX + this.sideW, this.sideY + this.sideH, 0xFF11151D);
        drawOutline(graphics, this.sideX, this.sideY, this.sideW, this.sideH, 0xFF2A3446);
        graphics.text(this.font, Component.translatable("gui.terminalmod.guidebook.chapters"), this.sideX + 8, this.sideY + 6, 0xFF7A8B9E, false);
        graphics.fill(this.sideX + 4, this.sideY + 18, this.sideX + this.sideW - 4, this.sideY + 19, 0xFF222A38);

        for (int i = 0; i < GuidebookChapter.CHAPTERS.size(); i++) {
            GuidebookChapter chapter = GuidebookChapter.CHAPTERS.get(i);
            int btnY = this.sideY + 22 + i * 32;
            int btnW = this.sideW - 8;
            int btnH = 28;
            boolean isSelected = (i == this.selectedChapterIndex);
            boolean isHovered = insideRect(mouseX, mouseY, this.sideX + 4, btnY, btnW, btnH);

            int bg = isSelected ? 0x4400E5FF : (isHovered ? 0x223A4458 : 0xFF161C26);
            int border = isSelected ? 0xFF00E5FF : (isHovered ? 0xFF4A5A72 : 0xFF252E3D);

            graphics.fill(this.sideX + 4, btnY, this.sideX + 4 + btnW, btnY + btnH, bg);
            drawOutline(graphics, this.sideX + 4, btnY, btnW, btnH, border);

            // Icon
            graphics.item(chapter.getIcon(), this.sideX + 6, btnY + 6);

            // Title
            int textColor = isSelected ? 0xFF00E5FF : (isHovered ? 0xFFFFFFFF : 0xFFC0CAD6);
            String titleStr = chapter.getTitle().getString();
            int maxTitleW = btnW - 24;
            if (this.font.width(titleStr) > maxTitleW) {
                titleStr = this.font.plainSubstrByWidth(titleStr, maxTitleW - 6) + "...";
            }
            graphics.text(this.font, titleStr, this.sideX + 24, btnY + 10, textColor, false);
        }

        // 4. Right Content Panel
        graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, 0xFF161B24);
        drawOutline(graphics, this.panelX, this.panelY, this.panelW, this.panelH, 0xFF2A3446);

        GuidebookChapter activeChapter = GuidebookChapter.CHAPTERS.get(this.selectedChapterIndex);

        // Header: Active Chapter Icon + Title
        graphics.item(activeChapter.getIcon(), this.panelX + 8, this.panelY + 6);
        graphics.text(this.font, activeChapter.getTitle(), this.panelX + 28, this.panelY + 10, 0xFF00E5FF, false);
        graphics.fill(this.panelX + 8, this.panelY + 25, this.panelX + this.panelW - 8, this.panelY + 26, 0xFF2A3446);

        // Calculate total content height for scrollbar
        int totalHeight = 0;
        for (String pKey : activeChapter.contentKeys()) {
            Component comp = Component.translatable(pKey);
            List<FormattedCharSequence> lines = this.font.split(comp, this.viewW);
            totalHeight += lines.size() * (this.font.lineHeight + 1) + 8;
        }
        this.maxScroll = Math.max(0, totalHeight - this.viewH);
        this.scrollAmount = Mth.clamp(this.scrollAmount, 0.0, this.maxScroll);

        // Render scrollable text with scissor clipping
        graphics.enableScissor(this.viewX, this.viewY, this.viewX + this.viewW, this.viewY + this.viewH);

        int curY = this.viewY - (int) this.scrollAmount;
        for (String pKey : activeChapter.contentKeys()) {
            Component comp = Component.translatable(pKey);
            List<FormattedCharSequence> lines = this.font.split(comp, this.viewW);
            for (FormattedCharSequence line : lines) {
                if (curY + this.font.lineHeight >= this.viewY && curY <= this.viewY + this.viewH) {
                    graphics.text(this.font, line, this.viewX, curY, 0xFFE0E0E0, false);
                }
                curY += this.font.lineHeight + 1;
            }
            curY += 8; // inter-paragraph spacing
        }

        graphics.disableScissor();

        // 5. Scrollbar
        if (this.maxScroll > 0) {
            graphics.fill(this.sbX, this.sbY, this.sbX + this.sbW, this.sbY + this.sbH, 0xFF11151D);
            int thumbH = Math.max(16, (int) ((float) this.viewH / totalHeight * this.viewH));
            int thumbY = this.sbY + (int) ((float) this.scrollAmount / this.maxScroll * (this.sbH - thumbH));
            boolean sbHovered = insideRect(mouseX, mouseY, this.sbX - 1, this.sbY, this.sbW + 2, this.sbH);
            int thumbColor = (this.isDraggingScrollbar || sbHovered) ? 0xFF00E5FF : 0xFF3A4659;
            graphics.fill(this.sbX, thumbY, this.sbX + this.sbW, thumbY + thumbH, thumbColor);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (insideRect(mouseX, mouseY, this.panelX, this.panelY, this.panelW, this.panelH)) {
            this.scrollAmount = Mth.clamp(this.scrollAmount - scrollY * 16.0, 0.0, this.maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();

        if (event.button() == 0) {
            // Close button click
            int closeX = this.guiLeft + this.guiW - 20;
            int closeY = this.guiTop + 5;
            if (insideRect(mx, my, closeX, closeY, 15, 15)) {
                this.onClose();
                return true;
            }

            // Chapter sidebar selection
            for (int i = 0; i < GuidebookChapter.CHAPTERS.size(); i++) {
                int btnY = this.sideY + 22 + i * 32;
                if (insideRect(mx, my, this.sideX + 4, btnY, this.sideW - 8, 28)) {
                    if (this.selectedChapterIndex != i) {
                        this.selectedChapterIndex = i;
                        this.scrollAmount = 0.0;
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    }
                    return true;
                }
            }

            // Scrollbar track click
            if (this.maxScroll > 0 && insideRect(mx, my, this.sbX - 2, this.sbY, this.sbW + 4, this.sbH)) {
                this.isDraggingScrollbar = true;
                updateScrollFromMouse(my);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            this.isDraggingScrollbar = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.isDraggingScrollbar) {
            updateScrollFromMouse(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    private void updateScrollFromMouse(double mouseY) {
        if (this.maxScroll <= 0) return;
        double relativeY = Mth.clamp(mouseY - this.sbY, 0.0, this.sbH);
        this.scrollAmount = (relativeY / this.sbH) * this.maxScroll;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void drawOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private boolean insideRect(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }
}
