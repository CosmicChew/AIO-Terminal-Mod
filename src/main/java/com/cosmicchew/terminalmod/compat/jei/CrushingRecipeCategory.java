package com.cosmicchew.terminalmod.compat.jei;

import com.cosmicchew.terminalmod.block.entity.BasicCrusherBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.recipe.CrushingRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public class CrushingRecipeCategory implements IRecipeCategory<CrushingRecipe> {
    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawableAnimated animatedArrow;
    private final Component title;

    public CrushingRecipeCategory(IGuiHelper guiHelper) {
        this.title = Component.translatable("block.terminalmod.basic_crusher");
        this.icon = guiHelper.createDrawableItemLike(ModItems.BASIC_CRUSHER_BLOCK_ITEM.get());
        this.background = guiHelper.createBlankDrawable(120, 44);
        this.animatedArrow = guiHelper.createAnimatedRecipeArrow(100);
    }

    @Override
    public IRecipeType<CrushingRecipe> getRecipeType() {
        return TerminalJeiPlugin.CRUSHING_TYPE;
    }

    @Override
    public Component getTitle() {
        return this.title;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public int getWidth() {
        return 120;
    }

    @Override
    public int getHeight() {
        return 44;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, CrushingRecipe recipe, IFocusGroup focuses) {
        // Input slot on the left (14, 13)
        builder.addInputSlot(14, 13)
                .add(recipe.getInput())
                .setStandardSlotBackground();

        // Output slot on the right with exact count (82, 13)
        builder.addOutputSlot(82, 13)
                .addItemStack(recipe.getResult())
                .setOutputSlotBackground();
    }

    @Override
    public void draw(CrushingRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        // Draw the animated progress arrow at (46, 13)
        this.animatedArrow.draw(graphics, 46, 13);

        // Subtle note below arrow indicating steam requirement
        Component note = Component.literal("Steam Req.").withStyle(ChatFormatting.DARK_GRAY);
        int noteX = 46 + (24 - Minecraft.getInstance().font.width(note)) / 2;
        graphics.text(Minecraft.getInstance().font, note, noteX, 33, 0xFF888888, false);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, CrushingRecipe recipe, IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        // Hover tooltip over progress arrow or steam note
        if (mouseX >= 44 && mouseX < 72 && mouseY >= 10 && mouseY < 42) {
            tooltip.add(Component.literal("Basic Crusher Operation").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            tooltip.add(Component.literal("• Duration: 5.0s (100 ticks)").withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal("• Requires Steam Pressure (Fuel + Water)").withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.literal("• Min Operating Pressure: " + BasicCrusherBlockEntity.OPERATING_PRESSURE_THRESHOLD + " PSI").withStyle(ChatFormatting.RED));
            tooltip.add(Component.literal("• Boils water with burning fuel to build steam").withStyle(ChatFormatting.GRAY));
        }
    }
}
