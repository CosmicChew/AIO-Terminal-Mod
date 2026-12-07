package com.cosmicchew.terminalmod.client.gui;

import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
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

    private final int guiW = 420;
    private final int guiH = 220;
    private int guiLeft;
    private int guiTop;

    // Sidebar dimensions
    private int sideX;
    private int sideY;
    private final int sideW = 180;
    private int sideH;
    private double sideScrollAmount = 0.0;
    private double maxSideScroll = 0.0;

    // Content panel dimensions
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;

    // Content viewport (scrollable & scissored for text chapters)
    private int viewX;
    private int viewY;
    private int viewW;
    private int viewH;

    // Scrollbar dimensions for text chapters
    private int sbX;
    private int sbY;
    private final int sbW = 5;
    private int sbH;

    private int selectedChapterIndex = 0;
    private double scrollAmount = 0.0;
    private double maxScroll = 0.0;
    private boolean isDraggingScrollbar = false;
    private ItemStack bookIcon = ItemStack.EMPTY;

    // 3D Multiblock Visualizer State
    private static final int[] PREVIEW_SIZES = {3, 5, 7, 9, 11, 13, 15, 17, 18};
    private int previewSizeIndex = 1; // Default 5x5x5
    private int previewLayerFilter = 0; // 0 = All Layers, 1..size = Y layer
    private float previewYaw = 35.0F;
    private float previewPitch = 24.0F;
    private float previewZoom = 1.0F;
    private boolean isDragging3DPreview = false;
    private int previewVpX, previewVpY, previewVpW, previewVpH;
    private int previewCtrlY;

    // Recipes Chapter UI State
    private EditBox searchBox;
    private final List<ItemStack> allModItems = new ArrayList<>();
    private final List<ItemStack> filteredModItems = new ArrayList<>();
    private double recipeGridScroll = 0.0;
    private double maxRecipeGridScroll = 0.0;
    private ItemStack selectedRecipeItem = null;
    private int detailRecipeIndex = 0;
    private String savedSearchQuery = "";

    public GuidebookScreen() {
        this(null);
    }

    public GuidebookScreen(@org.jspecify.annotations.Nullable Screen parentScreen) {
        super(Component.translatable("gui.aioterminalmod.guidebook.title"));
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

        this.panelX = this.sideX + this.sideW + 4;
        this.panelY = this.guiTop + 28;
        this.panelW = this.guiLeft + this.guiW - 6 - this.panelX;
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

        // Initialize Mod Items list once
        if (this.allModItems.isEmpty()) {
            populateModItems();
        }

        // Setup Search Box
        int searchX = this.panelX + 8;
        int searchY = this.panelY + 28;
        int searchW = this.panelW - 16;
        int searchH = 14;

        this.searchBox = new EditBox(this.font, searchX + 4, searchY + 3, searchW - 8, 10, Component.translatable("gui.aioterminalmod.guidebook.recipes.search_hint"));
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(0xFF00E5FF);
        this.searchBox.setTextColorUneditable(0xFF7F8C8D);
        this.searchBox.setTextShadow(false);
        this.searchBox.setMaxLength(64);
        if (!this.savedSearchQuery.isEmpty()) {
            this.searchBox.setValue(this.savedSearchQuery);
        }
        this.searchBox.setResponder(text -> {
            this.savedSearchQuery = text;
            this.recipeGridScroll = 0.0;
            filterRecipeItems(text);
        });
        this.addRenderableWidget(this.searchBox);

        updateSearchBoxVisibility();
        filterRecipeItems(this.searchBox.getValue());
    }

    private void populateModItems() {
        this.allModItems.clear();
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if ("aioterminalmod".equals(id.getNamespace())) {
                this.allModItems.add(new ItemStack(item));
            }
        }
    }

    private void filterRecipeItems(String query) {
        this.filteredModItems.clear();
        String q = query.trim().toLowerCase();
        for (ItemStack stack : this.allModItems) {
            if (q.isEmpty()) {
                this.filteredModItems.add(stack);
            } else {
                String name = stack.getHoverName().getString().toLowerCase();
                String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase();
                if (name.contains(q) || path.contains(q)) {
                    this.filteredModItems.add(stack);
                }
            }
        }
    }

    private boolean isRecipesChapter() {
        if (this.selectedChapterIndex < 0 || this.selectedChapterIndex >= GuidebookChapter.CHAPTERS.size()) return false;
        return "recipes".equals(GuidebookChapter.CHAPTERS.get(this.selectedChapterIndex).id());
    }

    private void updateSearchBoxVisibility() {
        if (this.searchBox != null) {
            boolean visible = isRecipesChapter() && (this.selectedRecipeItem == null);
            this.searchBox.setVisible(visible);
            this.searchBox.setEditable(visible);
            if (visible) {
                this.searchBox.setFocused(true);
            } else {
                this.searchBox.setFocused(false);
            }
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
        graphics.text(this.font, Component.translatable("gui.aioterminalmod.guidebook.title"), this.guiLeft + 26, this.guiTop + 9, 0xFF00E5FF, false);

        // Close button '✕'
        int closeX = this.guiLeft + this.guiW - 20;
        int closeY = this.guiTop + 5;
        boolean closeHovered = insideRect(mouseX, mouseY, closeX, closeY, 15, 15);
        graphics.fill(closeX, closeY, closeX + 15, closeY + 15, closeHovered ? 0xFF882222 : 0xFF1E2430);
        drawOutline(graphics, closeX, closeY, 15, 15, closeHovered ? 0xFFFF4444 : 0xFF3A4458);
        graphics.centeredText(this.font, "✕", closeX + 8, closeY + 4, closeHovered ? 0xFFFFFFFF : 0xFFCCCCCC);

        // 3. Left Sidebar (Chapter list with vertical scrolling support)
        graphics.fill(this.sideX, this.sideY, this.sideX + this.sideW, this.sideY + this.sideH, 0xFF11151D);
        drawOutline(graphics, this.sideX, this.sideY, this.sideW, this.sideH, 0xFF2A3446);
        graphics.text(this.font, Component.translatable("gui.aioterminalmod.guidebook.chapters"), this.sideX + 8, this.sideY + 6, 0xFF7A8B9E, false);
        graphics.fill(this.sideX + 4, this.sideY + 18, this.sideX + this.sideW - 4, this.sideY + 19, 0xFF222A38);

        int sideContentY = this.sideY + 22;
        int sideContentH = this.sideH - 26;
        int chapterRowPitch = 26;
        int totalSidebarHeight = GuidebookChapter.CHAPTERS.size() * chapterRowPitch;
        this.maxSideScroll = Math.max(0, totalSidebarHeight - sideContentH);
        this.sideScrollAmount = Mth.clamp(this.sideScrollAmount, 0.0, this.maxSideScroll);

        graphics.enableScissor(this.sideX + 2, sideContentY, this.sideX + this.sideW - 2, sideContentY + sideContentH);

        for (int i = 0; i < GuidebookChapter.CHAPTERS.size(); i++) {
            GuidebookChapter chapter = GuidebookChapter.CHAPTERS.get(i);
            int btnY = sideContentY + i * chapterRowPitch - (int) this.sideScrollAmount;
            int btnW = (this.maxSideScroll > 0) ? (this.sideW - 14) : (this.sideW - 8);
            int btnH = 24;
            boolean isSelected = (i == this.selectedChapterIndex);
            boolean isHovered = insideRect(mouseX, mouseY, this.sideX + 4, btnY, btnW, btnH) && (btnY >= sideContentY - 2 && btnY + btnH <= sideContentY + sideContentH + 2);

            int bg = isSelected ? 0x4400E5FF : (isHovered ? 0x223A4458 : 0xFF161C26);
            int border = isSelected ? 0xFF00E5FF : (isHovered ? 0xFF4A5A72 : 0xFF252E3D);

            graphics.fill(this.sideX + 4, btnY, this.sideX + 4 + btnW, btnY + btnH, bg);
            drawOutline(graphics, this.sideX + 4, btnY, btnW, btnH, border);

            // Icon
            graphics.item(chapter.getIcon(), this.sideX + 6, btnY + 4);

            // Title
            int textColor = isSelected ? 0xFF00E5FF : (isHovered ? 0xFFFFFFFF : 0xFFC0CAD6);
            String titleStr = chapter.getTitle().getString();
            int maxTitleW = btnW - 24;
            if (this.font.width(titleStr) > maxTitleW) {
                titleStr = this.font.plainSubstrByWidth(titleStr, maxTitleW - 6) + "...";
            }
            graphics.text(this.font, titleStr, this.sideX + 24, btnY + 8, textColor, false);
        }

        graphics.disableScissor();

        // Sidebar scrollbar if needed
        if (this.maxSideScroll > 0) {
            int ssbX = this.sideX + this.sideW - 7;
            graphics.fill(ssbX, sideContentY, ssbX + 3, sideContentY + sideContentH, 0xFF0E1218);
            int sThumbH = Math.max(16, (int) ((float) sideContentH / totalSidebarHeight * sideContentH));
            int sThumbY = sideContentY + (int) ((float) this.sideScrollAmount / this.maxSideScroll * (sideContentH - sThumbH));
            graphics.fill(ssbX, sThumbY, ssbX + 3, sThumbY + sThumbH, 0xFF3A4659);
        }

        // 4. Right Content Panel
        graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, 0xFF161B24);
        drawOutline(graphics, this.panelX, this.panelY, this.panelW, this.panelH, 0xFF2A3446);

        GuidebookChapter activeChapter = GuidebookChapter.CHAPTERS.get(this.selectedChapterIndex);

        // Header: Active Chapter Icon + Title
        graphics.item(activeChapter.getIcon(), this.panelX + 8, this.panelY + 6);
        graphics.text(this.font, activeChapter.getTitle(), this.panelX + 28, this.panelY + 10, 0xFF00E5FF, false);
        graphics.fill(this.panelX + 8, this.panelY + 25, this.panelX + this.panelW - 8, this.panelY + 26, 0xFF2A3446);

        ItemStack tooltipStack = null;

        if (isRecipesChapter()) {
            // Render Interactive Recipes Chapter
            tooltipStack = renderRecipesChapter(graphics, mouseX, mouseY, partialTick);
        } else {
            // Render Standard Text Chapter
            renderTextChapter(graphics, activeChapter, mouseX, mouseY);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // Render Tooltip for Hovered Item if applicable
        if (tooltipStack != null && !tooltipStack.isEmpty() && this.minecraft != null) {
            graphics.setComponentTooltipForNextFrame(this.font, Screen.getTooltipFromItem(this.minecraft, tooltipStack), mouseX, mouseY);
        }
    }

    private void renderTextChapter(GuiGraphicsExtractor graphics, GuidebookChapter activeChapter, int mouseX, int mouseY) {
        boolean is3DChapter = isMultiblock3DChapter();

        // Calculate total content height for scrollbar
        int totalHeight = is3DChapter ? 156 : 0;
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
        if (is3DChapter) {
            curY = renderMultiblock3DWidget(graphics, curY, mouseX, mouseY, getActive3DMode());
        }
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

        // Scrollbar
        if (this.maxScroll > 0) {
            graphics.fill(this.sbX, this.sbY, this.sbX + this.sbW, this.sbY + this.sbH, 0xFF11151D);
            int thumbH = Math.max(16, (int) ((float) this.viewH / totalHeight * this.viewH));
            int thumbY = this.sbY + (int) ((float) this.scrollAmount / this.maxScroll * (this.sbH - thumbH));
            boolean sbHovered = insideRect(mouseX, mouseY, this.sbX - 1, this.sbY, this.sbW + 2, this.sbH);
            int thumbColor = (this.isDraggingScrollbar || sbHovered) ? 0xFF00E5FF : 0xFF3A4659;
            graphics.fill(this.sbX, thumbY, this.sbX + this.sbW, thumbY + thumbH, thumbColor);
        }
    }

    private ItemStack renderRecipesChapter(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.selectedRecipeItem != null) {
            return renderRecipeDetailView(graphics, mouseX, mouseY);
        } else {
            return renderRecipeGridView(graphics, mouseX, mouseY);
        }
    }

    private ItemStack renderRecipeGridView(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Search Box Housing
        int searchX = this.panelX + 8;
        int searchY = this.panelY + 28;
        int searchW = this.panelW - 16;
        int searchH = 14;

        boolean searchHovered = insideRect(mouseX, mouseY, searchX, searchY, searchW, searchH);
        boolean searchFocused = (this.searchBox != null && this.searchBox.isFocused());
        graphics.fill(searchX, searchY, searchX + searchW, searchY + searchH, 0xFF10141C);
        drawOutline(graphics, searchX, searchY, searchW, searchH, searchFocused ? 0xFF00E5FF : (searchHovered ? 0xFF4A5A72 : 0xFF2A3446));

        // Draw Search Icon or Placeholder
        if (this.searchBox != null && this.searchBox.getValue().isEmpty()) {
            graphics.text(this.font, Component.translatable("gui.aioterminalmod.guidebook.recipes.search_hint"), searchX + 6, searchY + 3, 0xFF5D6D7E, false);
        }

        // Grid Viewport
        int gridX = this.panelX + 8;
        int gridY = this.panelY + 46;
        int gridW = this.panelW - 16;
        int gridH = this.panelH - 52;

        if (this.filteredModItems.isEmpty()) {
            graphics.centeredText(this.font, Component.translatable("gui.aioterminalmod.guidebook.recipes.no_matches"), gridX + gridW / 2, gridY + gridH / 2 - 4, 0xFF7A8B9E);
            return null;
        }

        int cols = 10;
        int slotPitch = 19;
        int totalRows = (int) Math.ceil((double) this.filteredModItems.size() / cols);
        int totalGridH = totalRows * slotPitch;
        this.maxRecipeGridScroll = Math.max(0, totalGridH - gridH);
        this.recipeGridScroll = Mth.clamp(this.recipeGridScroll, 0.0, this.maxRecipeGridScroll);

        int slotStartX = gridX + (gridW - (cols * slotPitch - 1)) / 2;
        int slotStartY = gridY;

        ItemStack hoveredStack = null;

        graphics.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);

        for (int i = 0; i < this.filteredModItems.size(); i++) {
            ItemStack stack = this.filteredModItems.get(i);
            int row = i / cols;
            int col = i % cols;
            int sx = slotStartX + col * slotPitch;
            int sy = slotStartY + row * slotPitch - (int) this.recipeGridScroll;

            if (sy + 18 < gridY || sy > gridY + gridH) continue;

            boolean hovered = insideRect(mouseX, mouseY, sx, sy, 18, 18) && (mouseY >= gridY && mouseY <= gridY + gridH);
            graphics.fill(sx, sy, sx + 18, sy + 18, hovered ? 0x4400E5FF : 0xFF11151D);
            drawOutline(graphics, sx, sy, 18, 18, hovered ? 0xFF00E5FF : 0xFF2A3446);

            graphics.item(stack, sx + 1, sy + 1);

            if (hovered) {
                hoveredStack = stack;
            }
        }

        graphics.disableScissor();

        // Recipe Grid Scrollbar
        if (this.maxRecipeGridScroll > 0) {
            int rsbX = this.panelX + this.panelW - 7;
            graphics.fill(rsbX, gridY, rsbX + 3, gridY + gridH, 0xFF0E1218);
            int rThumbH = Math.max(16, (int) ((float) gridH / totalGridH * gridH));
            int rThumbY = gridY + (int) ((float) this.recipeGridScroll / this.maxRecipeGridScroll * (gridH - rThumbH));
            graphics.fill(rsbX, rThumbY, rsbX + 3, rThumbY + rThumbH, 0xFF3A4659);
        }

        return hoveredStack;
    }

    private ItemStack renderRecipeDetailView(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (this.selectedRecipeItem == null) return null;

        // 1. Top Navigation Bar: [← Back] Button
        int backX = this.panelX + 8;
        int backY = this.panelY + 28;
        int backW = 46;
        int backH = 14;

        boolean backHovered = insideRect(mouseX, mouseY, backX, backY, backW, backH);
        graphics.fill(backX, backY, backX + backW, backY + backH, backHovered ? 0xFF222C38 : 0xFF141922);
        drawOutline(graphics, backX, backY, backW, backH, backHovered ? 0xFF00E5FF : 0xFF3A4659);
        graphics.text(this.font, Component.translatable("gui.aioterminalmod.guidebook.recipes.back"), backX + 6, backY + 3, backHovered ? 0xFF00E5FF : 0xFFB0BAC6, false);

        // Display Selected Item Title
        String title = this.selectedRecipeItem.getHoverName().getString();
        int maxTitleW = this.panelW - 90;
        if (this.font.width(title) > maxTitleW) {
            title = this.font.plainSubstrByWidth(title, maxTitleW - 6) + "...";
        }
        graphics.text(this.font, title, this.panelX + 60, this.panelY + 31, 0xFFFFFFFF, false);

        // Retrieve Recipes for item
        List<GuidebookRecipeData.DisplayRecipe> recipes = GuidebookRecipeData.getRecipesFor(this.selectedRecipeItem.getItem());
        ItemStack hoveredStack = null;

        if (recipes.isEmpty()) {
            // No Crafting Recipe -> Render Special Acquisition Card
            renderSpecialAcquisitionCard(graphics, mouseX, mouseY);
            return null;
        }

        // Clamp Detail Recipe Index
        if (this.detailRecipeIndex < 0 || this.detailRecipeIndex >= recipes.size()) {
            this.detailRecipeIndex = 0;
        }
        GuidebookRecipeData.DisplayRecipe recipe = recipes.get(this.detailRecipeIndex);

        // If multiple recipes, render [<] [>] switcher
        if (recipes.size() > 1) {
            int switchX = this.panelX + this.panelW - 54;
            int switchY = this.panelY + 28;
            graphics.text(this.font, (this.detailRecipeIndex + 1) + "/" + recipes.size(), switchX + 16, switchY + 3, 0xFF7A8B9E, false);

            boolean prevHover = insideRect(mouseX, mouseY, switchX, switchY, 12, 14);
            graphics.fill(switchX, switchY, switchX + 12, switchY + 14, prevHover ? 0xFF222C38 : 0xFF141922);
            drawOutline(graphics, switchX, switchY, 12, 14, prevHover ? 0xFF00E5FF : 0xFF3A4659);
            graphics.text(this.font, "<", switchX + 3, switchY + 3, prevHover ? 0xFF00E5FF : 0xFFB0BAC6, false);

            boolean nextHover = insideRect(mouseX, mouseY, switchX + 38, switchY, 12, 14);
            graphics.fill(switchX + 38, switchY, switchX + 50, switchY + 14, nextHover ? 0xFF222C38 : 0xFF141922);
            drawOutline(graphics, switchX + 38, switchY, 12, 14, nextHover ? 0xFF00E5FF : 0xFF3A4659);
            graphics.text(this.font, ">", switchX + 41, switchY + 3, nextHover ? 0xFF00E5FF : 0xFFB0BAC6, false);
        }

        // Crafting Matrix Rendering (3x3 grid + arrow + output slot)
        int slotPitch = 19;
        int gridStartX = this.panelX + (this.panelW - (3 * slotPitch + 62)) / 2;
        int gridStartY = this.panelY + 54;

        // Background chassis for crafting table
        graphics.fill(gridStartX - 4, gridStartY - 4, gridStartX + 3 * slotPitch + 62, gridStartY + 3 * slotPitch + 4, 0xFF10141C);
        drawOutline(graphics, gridStartX - 4, gridStartY - 4, 3 * slotPitch + 66, 3 * slotPitch + 8, 0xFF2A3446);

        // 3x3 Grid Slots
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int slotIdx = r * 3 + c;
                int sx = gridStartX + c * slotPitch;
                int sy = gridStartY + r * slotPitch;

                boolean slotHovered = insideRect(mouseX, mouseY, sx, sy, 18, 18);
                graphics.fill(sx, sy, sx + 18, sy + 18, slotHovered ? 0x3300E5FF : 0xFF141922);
                drawOutline(graphics, sx, sy, 18, 18, slotHovered ? 0xFF00E5FF : 0xFF252E3E);

                GuidebookRecipeData.DisplaySlot dSlot = recipe.grid()[slotIdx];
                ItemStack inSlot = dSlot.getActiveStack();
                if (!inSlot.isEmpty()) {
                    graphics.item(inSlot, sx + 1, sy + 1);
                    if (slotHovered) {
                        hoveredStack = inSlot;
                    }
                }
            }
        }

        // Crafting Arrow
        int arrowX = gridStartX + 3 * slotPitch + 8;
        int arrowY = gridStartY + slotPitch + 4;
        graphics.text(this.font, "➔", arrowX, arrowY, 0xFF00E5FF, false);

        // Output Slot (24x24 highlighted box)
        int outX = gridStartX + 3 * slotPitch + 28;
        int outY = gridStartY + slotPitch - 2;
        boolean outHovered = insideRect(mouseX, mouseY, outX, outY, 22, 22);

        graphics.fill(outX, outY, outX + 22, outY + 22, outHovered ? 0x4400E5FF : 0xFF1A2230);
        drawOutline(graphics, outX, outY, 22, 22, outHovered ? 0xFF00E5FF : 0xFF00B4D8);

        ItemStack outStack = recipe.createResultStack();
        graphics.item(outStack, outX + 3, outY + 3);
        graphics.itemDecorations(this.font, outStack, outX + 3, outY + 3);
        if (outHovered) {
            hoveredStack = outStack;
        }

        // Crafting Type Label
        int labelY = gridStartY + 3 * slotPitch + 12;
        String typeLabel = recipe.isShapeless() ? "gui.aioterminalmod.guidebook.recipes.shapeless" : "gui.aioterminalmod.guidebook.recipes.shaped";
        graphics.centeredText(this.font, Component.translatable(typeLabel), this.panelX + this.panelW / 2, labelY, 0xFF00E5FF);

        // Subtitle Tip
        graphics.centeredText(this.font, "• Multi-item ingredient slots cycle every ~1s", this.panelX + this.panelW / 2, labelY + 14, 0xFF5D6D7E);

        return hoveredStack;
    }

    private void renderSpecialAcquisitionCard(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int cardX = this.panelX + 14;
        int cardY = this.panelY + 50;
        int cardW = this.panelW - 28;
        int cardH = this.panelH - 60;

        graphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, 0xFF10141C);
        drawOutline(graphics, cardX, cardY, cardW, cardH, 0xFFFFA000);

        // Centered Item Icon
        graphics.item(this.selectedRecipeItem, cardX + cardW / 2 - 8, cardY + 10);

        // Header
        graphics.centeredText(this.font, Component.translatable("gui.aioterminalmod.guidebook.recipes.special_acquisition"), cardX + cardW / 2, cardY + 32, 0xFFFFA000);
        graphics.fill(cardX + 16, cardY + 44, cardX + cardW - 16, cardY + 45, 0xFF2A3446);

        // Note description
        String note = GuidebookRecipeData.getSpecialAcquisitionNote(this.selectedRecipeItem.getItem());
        if (note == null) {
            note = "This item is obtained through world interaction, terminal automation, or creative modes.";
        }
        List<FormattedCharSequence> lines = this.font.split(Component.literal(note), cardW - 20);
        int curY = cardY + 52;
        for (FormattedCharSequence line : lines) {
            graphics.text(this.font, line, cardX + 10, curY, 0xFFE0E0E0, false);
            curY += this.font.lineHeight + 2;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // Sidebar scrolling
        if (insideRect(mouseX, mouseY, this.sideX, this.sideY, this.sideW, this.sideH)) {
            if (this.maxSideScroll > 0) {
                this.sideScrollAmount = Mth.clamp(this.sideScrollAmount - scrollY * 16.0, 0.0, this.maxSideScroll);
                return true;
            }
        }

        // Recipes grid scrolling
        if (isRecipesChapter() && this.selectedRecipeItem == null) {
            if (insideRect(mouseX, mouseY, this.panelX, this.panelY, this.panelW, this.panelH)) {
                if (this.maxRecipeGridScroll > 0) {
                    this.recipeGridScroll = Mth.clamp(this.recipeGridScroll - scrollY * 19.0, 0.0, this.maxRecipeGridScroll);
                    return true;
                }
            }
        }

        // 3D Multiblock Visualizer scroll zoom
        if (isMultiblock3DChapter() && insideRect(mouseX, mouseY, this.previewVpX, this.previewVpY, this.previewVpW, this.previewVpH)) {
            this.previewZoom = Mth.clamp(this.previewZoom + (float) scrollY * 0.12F, 0.55F, 2.4F);
            return true;
        }

        // Text chapter scrolling
        if (!isRecipesChapter() && insideRect(mouseX, mouseY, this.panelX, this.panelY, this.panelW, this.panelH)) {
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
            int sideContentY = this.sideY + 22;
            int sideContentH = this.sideH - 26;
            int chapterRowPitch = 26;
            for (int i = 0; i < GuidebookChapter.CHAPTERS.size(); i++) {
                int btnY = sideContentY + i * chapterRowPitch - (int) this.sideScrollAmount;
                int btnW = (this.maxSideScroll > 0) ? (this.sideW - 14) : (this.sideW - 8);
                if (insideRect(mx, my, this.sideX + 4, btnY, btnW, 24) && (btnY >= sideContentY - 2 && btnY + 24 <= sideContentY + sideContentH + 2)) {
                    if (this.selectedChapterIndex != i) {
                        this.selectedChapterIndex = i;
                        this.scrollAmount = 0.0;
                        this.selectedRecipeItem = null;
                        this.detailRecipeIndex = 0;
                        updateSearchBoxVisibility();
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    }
                    return true;
                }
            }

            // Recipes Chapter Interactions
            if (isRecipesChapter()) {
                if (this.selectedRecipeItem != null) {
                    // Back button click
                    int backX = this.panelX + 8;
                    int backY = this.panelY + 28;
                    if (insideRect(mx, my, backX, backY, 46, 14)) {
                        this.selectedRecipeItem = null;
                        this.detailRecipeIndex = 0;
                        updateSearchBoxVisibility();
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                        return true;
                    }

                    // Recipe Switcher Prev/Next click
                    List<GuidebookRecipeData.DisplayRecipe> recipes = GuidebookRecipeData.getRecipesFor(this.selectedRecipeItem.getItem());
                    if (recipes.size() > 1) {
                        int switchX = this.panelX + this.panelW - 54;
                        int switchY = this.panelY + 28;
                        if (insideRect(mx, my, switchX, switchY, 12, 14)) {
                            this.detailRecipeIndex = (this.detailRecipeIndex - 1 + recipes.size()) % recipes.size();
                            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.9F));
                            return true;
                        }
                        if (insideRect(mx, my, switchX + 38, switchY, 12, 14)) {
                            this.detailRecipeIndex = (this.detailRecipeIndex + 1) % recipes.size();
                            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1F));
                            return true;
                        }
                    }
                } else {
                    // Item Grid click
                    int gridX = this.panelX + 8;
                    int gridY = this.panelY + 46;
                    int gridW = this.panelW - 16;
                    int gridH = this.panelH - 52;
                    int cols = 10;
                    int slotPitch = 19;
                    int slotStartX = gridX + (gridW - (cols * slotPitch - 1)) / 2;

                    for (int i = 0; i < this.filteredModItems.size(); i++) {
                        int row = i / cols;
                        int col = i % cols;
                        int sx = slotStartX + col * slotPitch;
                        int sy = gridY + row * slotPitch - (int) this.recipeGridScroll;

                        if (sy + 18 >= gridY && sy <= gridY + gridH && insideRect(mx, my, sx, sy, 18, 18)) {
                            this.selectedRecipeItem = this.filteredModItems.get(i);
                            this.detailRecipeIndex = 0;
                            updateSearchBoxVisibility();
                            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                            return true;
                        }
                    }
                }
            }

            // 3D Multiblock Visualizer interactions
            if (isMultiblock3DChapter()) {
                if (handleMultiblock3DClick(mx, my, doubleClick)) {
                    return true;
                }
            }

            // Scrollbar track click for text chapter
            if (!isRecipesChapter() && this.maxScroll > 0 && insideRect(mx, my, this.sbX - 2, this.sbY, this.sbW + 4, this.sbH)) {
                this.isDraggingScrollbar = true;
                updateScrollFromMouse(my);
                return true;
            }
        } else if (event.button() == 1) {
            // Right-click on search box clears search immediately
            if (isRecipesChapter() && this.selectedRecipeItem == null) {
                int searchX = this.panelX + 8;
                int searchY = this.panelY + 28;
                int searchW = this.panelW - 16;
                int searchH = 14;
                if (insideRect(mx, my, searchX, searchY, searchW, searchH)) {
                    if (this.searchBox != null) {
                        this.searchBox.setValue("");
                        this.searchBox.setFocused(true);
                        this.recipeGridScroll = 0.0;
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.8F));
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // When typing in search box, keep focus and swallow inventory keys like 'e'
        if (isRecipesChapter() && this.selectedRecipeItem == null && this.searchBox != null && this.searchBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                this.searchBox.setFocused(false);
                return true;
            }
            if (this.searchBox.keyPressed(event)) {
                return true;
            }
            return true;
        }

        // When in detail view, Escape or Backspace returns to grid view
        if (isRecipesChapter() && this.selectedRecipeItem != null) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_BACKSPACE) {
                this.selectedRecipeItem = null;
                this.detailRecipeIndex = 0;
                updateSearchBoxVisibility();
                return true;
            }
        }

        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (isRecipesChapter() && this.selectedRecipeItem == null && this.searchBox != null && this.searchBox.isFocused()) {
            if (this.searchBox.charTyped(event)) {
                return true;
            }
        }
        return super.charTyped(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            this.isDraggingScrollbar = false;
            this.isDragging3DPreview = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.isDragging3DPreview) {
            this.previewYaw += (float) dx * 1.15F;
            this.previewPitch = Mth.clamp(this.previewPitch + (float) dy * 1.15F, -85.0F, 85.0F);
            return true;
        }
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

    private boolean isMultiblock3DChapter() {
        if (this.selectedChapterIndex < 0 || this.selectedChapterIndex >= GuidebookChapter.CHAPTERS.size()) return false;
        String id = GuidebookChapter.CHAPTERS.get(this.selectedChapterIndex).id();
        return com.cosmicchew.terminalmod.block.multiblock.AioMultiblockRegistry.getByChapterId(id) != null;
    }

    private int getActive3DMode() {
        String id = GuidebookChapter.CHAPTERS.get(this.selectedChapterIndex).id();
        var def = com.cosmicchew.terminalmod.block.multiblock.AioMultiblockRegistry.getByChapterId(id);
        return def != null ? def.guidebookMode() : 0;
    }

    private void reset3DView() {
        this.previewYaw = 35.0F;
        this.previewPitch = 24.0F;
        this.previewZoom = 1.0F;
    }

    private int renderMultiblock3DWidget(GuiGraphicsExtractor graphics, int curY, int mouseX, int mouseY, int mode) {
        int minSizeIdx = (mode == 3) ? 1 : 0;
        int effectiveSizeIdx = Math.max(minSizeIdx, this.previewSizeIndex);
        int size = (mode == 2) ? 11 : PREVIEW_SIZES[effectiveSizeIdx];
        int maxLayer = (mode == 2) ? 9 : size;
        this.previewLayerFilter = Mth.clamp(this.previewLayerFilter, 0, maxLayer);

        this.previewVpX = this.viewX;
        this.previewVpY = curY;
        this.previewVpW = this.viewW - 2;
        this.previewVpH = 104;

        graphics.fill(this.previewVpX, this.previewVpY, this.previewVpX + this.previewVpW, this.previewVpY + this.previewVpH, 0xFF0A0E14);
        boolean vpHovered = insideRect(mouseX, mouseY, this.previewVpX, this.previewVpY, this.previewVpW, this.previewVpH);
        drawOutline(graphics, this.previewVpX, this.previewVpY, this.previewVpW, this.previewVpH,
                (vpHovered || this.isDragging3DPreview) ? 0xFF00E5FF : 0xFF253042);

        graphics.submitPictureInPictureRenderState(new MultiblockPreviewRenderState(
                mode,
                size,
                this.previewLayerFilter,
                this.previewYaw,
                this.previewPitch,
                this.previewZoom,
                this.previewVpX + 1,
                this.previewVpY + 1,
                this.previewVpX + this.previewVpW - 1,
                this.previewVpY + this.previewVpH - 1,
                graphics.peekScissorStack()
        ));

        // Hint overlay in top-left of viewport
        graphics.text(this.font, Component.translatable("gui.aioterminalmod.guidebook.3d.hint"),
                this.previewVpX + 4, this.previewVpY + 3, 0x997DD3FC, false);

        // Hover block raycast/projection tooltip inside viewport
        if (vpHovered && !this.isDragging3DPreview) {
            MultiblockPreviewPipRenderer.BlockRole hoveredRole = pickHovered3DBlock(
                    mode, size, this.previewLayerFilter, mouseX, mouseY);
            if (hoveredRole != null && hoveredRole != MultiblockPreviewPipRenderer.BlockRole.AIR) {
                String blockKey = (mode == 3)
                        ? switch (hoveredRole) {
                            case CASING -> "block.aioterminalmod.turbine_casing";
                            case GLASS -> "block.aioterminalmod.turbine_glass";
                            case PORT -> "block.aioterminalmod.steam_turbine_port";
                            case CONTROLLER -> "block.aioterminalmod.steam_turbine_controller";
                            case FUEL_ROD -> "block.aioterminalmod.turbine_rotor_blade";
                            case GRAPHITE -> "block.aioterminalmod.turbine_copper_coil";
                            default -> "";
                        }
                        : (mode == 2)
                        ? switch (hoveredRole) {
                            case CASING -> "block.aioterminalmod.aio_reinforced_titanium_truss";
                            case GRAPHITE -> "block.aioterminalmod.aio_carbon_tether_cable_block";
                            case FUEL_ROD -> "block.aioterminalmod.aio_superconducting_tether_core";
                            case PORT -> "block.aioterminalmod.aio_elevator_input_port";
                            case CONTROLLER -> "block.aioterminalmod.aio_orbital_space_elevator_controller";
                            case CONTROL_ROD -> "block.aioterminalmod.aio_heavy_water_cooling_manifold";
                            default -> "";
                        }
                        : (mode == 1)
                        ? switch (hoveredRole) {
                            case CASING -> "block.aioterminalmod.transformer_casing";
                            case GRAPHITE -> "block.aioterminalmod.transformer_core";
                            case PORT -> "block.aioterminalmod.power_bank_port";
                            case CONTROLLER -> "block.aioterminalmod.lead_acid_power_bank";
                            case CONTROL_ROD -> "block.aioterminalmod.transformer_bushing";
                            default -> "";
                        }
                        : switch (hoveredRole) {
                            case CASING -> "block.aioterminalmod.reactor_casing";
                            case GLASS -> "block.aioterminalmod.reactor_glass";
                            case PORT -> "block.aioterminalmod.reactor_port";
                            case CONTROLLER -> "block.aioterminalmod.basic_nuclear_reactor";
                            case FUEL_ROD -> "block.aioterminalmod.reactor_fuel_rod";
                            case GRAPHITE -> "block.aioterminalmod.graphite_moderator";
                            case CONTROL_ROD -> "block.aioterminalmod.reactor_control_rod";
                            case BUSBAR -> "block.aioterminalmod.reactor_copper_busbar";
                            default -> "";
                        };
                if (!blockKey.isEmpty()) {
                    graphics.setTooltipForNextFrame(this.font, List.of(Component.translatable(blockKey)),
                            java.util.Optional.empty(), ItemStack.EMPTY, mouseX, mouseY);
                }
            }
        }

        curY += this.previewVpH + 3;
        this.previewCtrlY = curY;

        // Controls row: [Min] [-] 5x5x5 [+] [Max] | [All] [-] L:All [+] | [Rst]
        int bx = this.viewX;
        drawMiniBtn(graphics, bx, curY, 22, 13, "Min", mouseX, mouseY, effectiveSizeIdx > minSizeIdx);
        bx += 24;
        drawMiniBtn(graphics, bx, curY, 13, 13, "-", mouseX, mouseY, effectiveSizeIdx > minSizeIdx);
        bx += 15;
        String sizeLabel = size + "x" + size + "x" + size;
        graphics.centeredText(this.font, sizeLabel, bx + 18, curY + 3, 0xFF00E5FF);
        bx += 38;
        drawMiniBtn(graphics, bx, curY, 13, 13, "+", mouseX, mouseY, effectiveSizeIdx < PREVIEW_SIZES.length - 1);
        bx += 15;
        drawMiniBtn(graphics, bx, curY, 22, 13, "Max", mouseX, mouseY, effectiveSizeIdx < PREVIEW_SIZES.length - 1);
        bx += 25;

        drawMiniBtn(graphics, bx, curY, 20, 13, "All", mouseX, mouseY, this.previewLayerFilter != 0);
        bx += 22;
        drawMiniBtn(graphics, bx, curY, 13, 13, "-", mouseX, mouseY, this.previewLayerFilter > 0);
        bx += 15;
        String layerLabel = (this.previewLayerFilter == 0) ? "L:All" : ("L:" + this.previewLayerFilter + "/" + size);
        graphics.centeredText(this.font, layerLabel, bx + 15, curY + 3, 0xFFFDE047);
        bx += 32;
        drawMiniBtn(graphics, bx, curY, 13, 13, "+", mouseX, mouseY, this.previewLayerFilter < size);
        bx += 16;
        drawMiniBtn(graphics, bx, curY, 22, 13, "Rst", mouseX, mouseY, true);

        curY += 16;

        // Required block count summary
        int[] counts = countBlueprintBlocks(mode, size, this.previewLayerFilter);
        String summary = (mode == 3)
                ? String.format("Casing:%d  Glass:%d  Rotor:%d  Coil:%d  Port:%d  Ctrl:1",
                        counts[0], counts[1], counts[2], counts[3], counts[5])
                : (mode == 1)
                ? String.format("Casing:%d  Core:%d  Bushing:%d  Port:%d  Ctrl:1",
                        counts[0], counts[3], counts[4], counts[5])
                : String.format("Casing:%d  Glass:%d  Fuel:%d  Graphite:%d  Cap:%d  Port:%d",
                        counts[0], counts[1], counts[2], counts[3], counts[4], counts[5]);
        graphics.text(this.font, Component.literal(summary), this.viewX + 2, curY, 0xFF94A3B8, false);
        curY += 14;

        // Legend line
        graphics.fill(this.viewX, curY, this.viewX + this.viewW, curY + 1, 0xFF252E3D);
        curY += 5;
        return curY;
    }

    private void drawMiniBtn(GuiGraphicsExtractor graphics, int x, int y, int w, int h, String label, int mouseX, int mouseY, boolean enabled) {
        boolean hovered = enabled && insideRect(mouseX, mouseY, x, y, w, h);
        graphics.fill(x, y, x + w, y + h, hovered ? 0xFF1E293B : 0xFF121722);
        drawOutline(graphics, x, y, w, h, hovered ? 0xFF00E5FF : (enabled ? 0xFF334155 : 0xFF1E2430));
        graphics.centeredText(this.font, label, x + w / 2, y + 3, enabled ? (hovered ? 0xFFFFFFFF : 0xFFE2E8F0) : 0xFF475569);
    }

    private boolean handleMultiblock3DClick(double mx, double my, boolean doubleClick) {
        if (insideRect(mx, my, this.previewVpX, this.previewVpY, this.previewVpW, this.previewVpH)) {
            if (doubleClick) {
                reset3DView();
                playClickSound();
                return true;
            }
            this.isDragging3DPreview = true;
            return true;
        }
        int minSizeIdx = (getActive3DMode() == 3) ? 1 : 0;
        int size = PREVIEW_SIZES[Math.max(minSizeIdx, this.previewSizeIndex)];
        int cy = this.previewCtrlY;
        int bx = this.viewX;
        if (insideRect(mx, my, bx, cy, 22, 13)) {
            this.previewSizeIndex = minSizeIdx;
            this.previewLayerFilter = 0;
            playClickSound();
            return true;
        }
        bx += 24;
        if (insideRect(mx, my, bx, cy, 13, 13)) {
            this.previewSizeIndex = Math.max(minSizeIdx, this.previewSizeIndex - 1);
            this.previewLayerFilter = Mth.clamp(this.previewLayerFilter, 0, PREVIEW_SIZES[this.previewSizeIndex]);
            playClickSound();
            return true;
        }
        bx += 15 + 38;
        if (insideRect(mx, my, bx, cy, 13, 13)) {
            this.previewSizeIndex = Math.min(PREVIEW_SIZES.length - 1, this.previewSizeIndex + 1);
            this.previewLayerFilter = Mth.clamp(this.previewLayerFilter, 0, PREVIEW_SIZES[this.previewSizeIndex]);
            playClickSound();
            return true;
        }
        bx += 15;
        if (insideRect(mx, my, bx, cy, 22, 13)) {
            this.previewSizeIndex = PREVIEW_SIZES.length - 1;
            this.previewLayerFilter = 0;
            playClickSound();
            return true;
        }
        bx += 25;
        if (insideRect(mx, my, bx, cy, 20, 13)) {
            this.previewLayerFilter = 0;
            playClickSound();
            return true;
        }
        bx += 22;
        if (insideRect(mx, my, bx, cy, 13, 13)) {
            this.previewLayerFilter = Math.max(0, this.previewLayerFilter - 1);
            playClickSound();
            return true;
        }
        bx += 15 + 32;
        if (insideRect(mx, my, bx, cy, 13, 13)) {
            this.previewLayerFilter = Math.min(size, this.previewLayerFilter + 1);
            playClickSound();
            return true;
        }
        bx += 16;
        if (insideRect(mx, my, bx, cy, 22, 13)) {
            reset3DView();
            playClickSound();
            return true;
        }
        return false;
    }

    private static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static int[] countBlueprintBlocks(int mode, int size, int layerFilter) {
        return com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry
                .computeGuidebookCounts(mode, size, layerFilter);
    }

    private MultiblockPreviewPipRenderer.@org.jspecify.annotations.Nullable BlockRole pickHovered3DBlock(int mode, int size, int layerFilter, int mouseX, int mouseY) {
        int vpW = Math.max(1, this.previewVpW - 2);
        int vpH = Math.max(1, this.previewVpH - 2);
        float baseScale = (Math.min(vpW, vpH) * 0.56F / size) * this.previewZoom;
        float cx = this.previewVpX + 1 + vpW * 0.5F;
        float cy = this.previewVpY + 1 + vpH * 0.5F;
        float centerOffset = (size - 1) * 0.5F;

        double radYaw = Math.toRadians(this.previewYaw);
        double radPitch = Math.toRadians(this.previewPitch);
        double cosY = Math.cos(radYaw), sinY = Math.sin(radYaw);
        double cosP = Math.cos(radPitch), sinP = Math.sin(radPitch);

        int mid = size / 2;
        double hitRadiusSq = Math.pow(Math.max(5.0F, baseScale * 0.55F), 2);
        double bestDepth = Double.NEGATIVE_INFINITY;
        MultiblockPreviewPipRenderer.BlockRole bestRole = null;

        for (int y = 0; y < size; y++) {
            if (layerFilter > 0 && (y + 1) != layerFilter) continue;
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    var role = MultiblockPreviewPipRenderer.classifyBlock(mode, x, y, z, size, mid);
                    if (role == MultiblockPreviewPipRenderer.BlockRole.AIR) continue;

                    double lx = x - centerOffset;
                    double ly = y - centerOffset;
                    double lz = z - centerOffset;

                    // Rotate Y (yaw), then X (pitch) matching PoseStack order
                    double rx1 = lx * cosY + lz * sinY;
                    double rz1 = -lx * sinY + lz * cosY;
                    double ry2 = ly * cosP - rz1 * sinP;
                    double rz2 = ly * sinP + rz1 * cosP;

                    double sx = cx + rx1 * baseScale;
                    double sy = cy - ry2 * baseScale;
                    double dx = mouseX - sx;
                    double dy = mouseY - sy;
                    if (dx * dx + dy * dy <= hitRadiusSq && rz2 > bestDepth) {
                        bestDepth = rz2;
                        bestRole = role;
                    }
                }
            }
        }
        return bestRole;
    }
}
