package com.cosmicchew.terminalmod.compat.jei;

import com.cosmicchew.terminalmod.init.ModItems;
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
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * Runtime-generated JEI categories for Essence Chamber, Compression Machine, and Terminal Mob Grinder
 * supporting all vanilla and third-party modded mobs discovered via {@code DynamicMobCatalog}.
 */
public final class MobGrindJeiCategories {
    private MobGrindJeiCategories() {}

    public record EssenceChamberJeiRecipe(
            ItemStack essenceInput,
            ItemStack signatureDrop,
            ItemStack coreOutput,
            int xpLevels
    ) {}

    public record CompressionJeiRecipe(
            ItemStack input1,
            ItemStack input2,
            ItemStack output,
            String modeLabel
    ) {}

    public record MobGrinderJeiRecipe(
            ItemStack canisterInput,
            ItemStack primaryDrop,
            ItemStack bonusEssence,
            String mobName,
            int durability,
            String tierLabel
    ) {}

    public static class EssenceChamberCategory implements IRecipeCategory<EssenceChamberJeiRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated animatedArrow;
        private final Component title = Component.translatable("block.aioterminalmod.essence_chamber");

        public EssenceChamberCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.ESSENCE_CHAMBER_BLOCK_ITEM.get());
            this.animatedArrow = guiHelper.createAnimatedRecipeArrow(80);
        }

        @Override public IRecipeType<EssenceChamberJeiRecipe> getRecipeType() { return TerminalJeiPlugin.ESSENCE_CHAMBER_TYPE; }
        @Override public Component getTitle() { return title; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 144; }
        @Override public int getHeight() { return 48; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, EssenceChamberJeiRecipe recipe, IFocusGroup focuses) {
            builder.addInputSlot(10, 12).add(recipe.essenceInput().copy()).setStandardSlotBackground();
            builder.addInputSlot(34, 12).add(recipe.signatureDrop().copy()).setStandardSlotBackground();
            builder.addOutputSlot(114, 12).addItemStack(recipe.coreOutput().copy()).setOutputSlotBackground();
        }

        @Override
        public void draw(EssenceChamberJeiRecipe recipe, IRecipeSlotsView slotsView, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            animatedArrow.draw(graphics, 68, 12);
            Component note = Component.literal(recipe.xpLevels() + " XP Lvls").withStyle(ChatFormatting.GREEN);
            graphics.text(Minecraft.getInstance().font, note, 60, 34, 0xFF55FF55, false);
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, EssenceChamberJeiRecipe recipe, IRecipeSlotsView slotsView, double mouseX, double mouseY) {
            if (mouseX >= 64 && mouseX < 102 && mouseY >= 10 && mouseY < 44) {
                tooltip.add(Component.literal("Essence Chamber Infusion").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Consumes 64x Mob Essence + 10x Signature Drop").withStyle(ChatFormatting.AQUA));
                tooltip.add(Component.literal("• Costs " + recipe.xpLevels() + " Player XP Levels").withStyle(ChatFormatting.GREEN));
            }
        }
    }

    public static class CompressionMachineCategory implements IRecipeCategory<CompressionJeiRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated animatedArrow;
        private final Component title = Component.translatable("block.aioterminalmod.compression_machine");

        public CompressionMachineCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.COMPRESSION_MACHINE_BLOCK_ITEM.get());
            this.animatedArrow = guiHelper.createAnimatedRecipeArrow(60);
        }

        @Override public IRecipeType<CompressionJeiRecipe> getRecipeType() { return TerminalJeiPlugin.COMPRESSION_MACHINE_TYPE; }
        @Override public Component getTitle() { return title; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 144; }
        @Override public int getHeight() { return 48; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, CompressionJeiRecipe recipe, IFocusGroup focuses) {
            builder.addInputSlot(10, 12).add(recipe.input1().copy()).setStandardSlotBackground();
            builder.addInputSlot(34, 12).add(recipe.input2().copy()).setStandardSlotBackground();
            builder.addOutputSlot(114, 12).addItemStack(recipe.output().copy()).setOutputSlotBackground();
        }

        @Override
        public void draw(CompressionJeiRecipe recipe, IRecipeSlotsView slotsView, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            animatedArrow.draw(graphics, 68, 12);
            Component note = Component.literal(recipe.modeLabel()).withStyle(ChatFormatting.AQUA);
            graphics.text(Minecraft.getInstance().font, note, 56, 34, 0xFF55FFFF, false);
        }
    }

    public static class MobGrinderCategory implements IRecipeCategory<MobGrinderJeiRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated animatedArrow;
        private final Component title = Component.literal("Terminal Mob Grinder");

        public MobGrinderCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.MOB_GRIND_MODULE.get());
            this.animatedArrow = guiHelper.createAnimatedRecipeArrow(100);
        }

        @Override public IRecipeType<MobGrinderJeiRecipe> getRecipeType() { return TerminalJeiPlugin.MOB_GRINDER_TYPE; }
        @Override public Component getTitle() { return title; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 156; }
        @Override public int getHeight() { return 50; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, MobGrinderJeiRecipe recipe, IFocusGroup focuses) {
            builder.addInputSlot(12, 14).add(recipe.canisterInput().copy()).setStandardSlotBackground();
            builder.addOutputSlot(98, 14).addItemStack(recipe.primaryDrop().copy()).setOutputSlotBackground();
            builder.addOutputSlot(124, 14).addItemStack(recipe.bonusEssence().copy()).setOutputSlotBackground();
        }

        @Override
        public void draw(MobGrinderJeiRecipe recipe, IRecipeSlotsView slotsView, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            animatedArrow.draw(graphics, 50, 14);
            Component info = Component.literal(String.format(Locale.US, "%s (%d cycles)", recipe.tierLabel(), recipe.durability()));
            graphics.text(Minecraft.getInstance().font, info, 12, 37, 0xFFAAAAAA, false);
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, MobGrinderJeiRecipe recipe, IRecipeSlotsView slotsView, double mouseX, double mouseY) {
            if (mouseX >= 46 && mouseX < 84 && mouseY >= 10 && mouseY < 46) {
                tooltip.add(Component.literal(recipe.mobName() + " Simulation").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Rolls the mob's full vanilla/modded loot table").withStyle(ChatFormatting.AQUA));
                tooltip.add(Component.literal("• 5% chance to refund 1x matching Essence").withStyle(ChatFormatting.GREEN));
            }
        }
    }
}
