package com.cosmicchew.terminalmod.compat.jei;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.recipe.AlloySmeltingRecipe;
import com.cosmicchew.terminalmod.recipe.CentrifugingRecipe;
import com.cosmicchew.terminalmod.recipe.ChanceOutput;
import com.cosmicchew.terminalmod.recipe.CrystallizingRecipe;
import com.cosmicchew.terminalmod.recipe.DistillingRecipe;
import com.cosmicchew.terminalmod.recipe.ElectrolyzingRecipe;
import com.cosmicchew.terminalmod.recipe.LiquidMixingRecipe;
import com.cosmicchew.terminalmod.recipe.SlicingRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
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
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;

/**
 * JEI recipe categories for all 7 Phase 2 tiered processing machine families.
 */
public final class TieredMachineRecipeCategories {
    private TieredMachineRecipeCategories() {}

    static void addSizedInput(IRecipeLayoutBuilder builder, int x, int y, SizedIngredient sized) {
        List<ItemStack> stacks = sized.ingredient().items()
                .map(holder -> new ItemStack(holder, sized.count()))
                .toList();
        IRecipeSlotBuilder slot = builder.addInputSlot(x, y).setStandardSlotBackground();
        if (!stacks.isEmpty()) {
            slot.addItemStacks(stacks);
        } else {
            slot.add(sized.ingredient());
        }
    }

    static void addFluidInput(IRecipeLayoutBuilder builder, int x, int y, SizedFluidIngredient sized) {
        IRecipeSlotBuilder slot = builder.addInputSlot(x, y)
                .setFluidRenderer(Math.max(1000, sized.amount()), false, 14, 44);
        for (var holder : sized.ingredient().fluids()) {
            slot.addFluidStack(holder.value(), sized.amount());
        }
    }

    static void addFluidOutput(IRecipeLayoutBuilder builder, int x, int y, FluidStack stack) {
        builder.addOutputSlot(x, y)
                .setFluidRenderer(Math.max(1000, stack.getAmount()), false, 14, 44)
                .addFluidStack(stack.getFluid(), stack.getAmount());
    }

    static void addChanceOutput(IRecipeLayoutBuilder builder, int x, int y, ChanceOutput output) {
        IRecipeSlotBuilder slot = builder.addOutputSlot(x, y)
                .addItemStack(output.createStack())
                .setOutputSlotBackground();
        if (output.chance() < 1.0F) {
            int pct = Math.round(output.chance() * 100.0F);
            slot.addRichTooltipCallback((view, tooltip) ->
                    tooltip.add(Component.literal("Chance: " + pct + "%").withStyle(ChatFormatting.YELLOW)));
        }
    }

    static void drawInfoText(GuiGraphicsExtractor graphics, int arrowX, int energy, int ticks, int minTier) {
        var font = Minecraft.getInstance().font;
        String txt = String.format("%,d FE • %.1fs", energy, ticks / 20.0);
        int tx = arrowX + 12 - font.width(txt) / 2;
        graphics.text(font, Component.literal(txt), tx, 38, 0xFF666666, false);
        if (minTier > 0) {
            MachineTier req = MachineTier.byIndex(minTier);
            Component tierComp = Component.literal(req.getDisplayName() + "+").withStyle(req.getChatColor());
            int tierX = arrowX + 12 - font.width(tierComp) / 2;
            graphics.text(font, tierComp, tierX, 4, req.getTrimColor(), false);
        }
    }

    static void addMachineTooltip(ITooltipBuilder tooltip, String title, int ticks, int energy, int minTier) {
        tooltip.add(Component.literal(title).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltip.add(Component.literal(String.format("• Base Time: %.1fs (%d ticks)", ticks / 20.0, ticks)).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal(String.format("• Energy Cost: %,d FE", energy)).withStyle(ChatFormatting.RED));
        if (minTier > 0) {
            MachineTier req = MachineTier.byIndex(minTier);
            tooltip.add(Component.literal("• Min Tier: " + req.getDisplayName()).withStyle(req.getChatColor()));
        }
        tooltip.add(Component.literal("• Scales 1x / 2x / 4x / 8x across tiers").withStyle(ChatFormatting.GRAY));
    }

    // ==================== 1. ALLOY SMELTER ====================
    public static class AlloySmeltingCategory implements IRecipeCategory<AlloySmeltingRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated arrow;

        public AlloySmeltingCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.ALLOY_SMELTER).get(MachineTier.BASIC).get());
            this.arrow = guiHelper.createAnimatedRecipeArrow(120);
        }

        @Override public IRecipeType<AlloySmeltingRecipe> getRecipeType() { return TerminalJeiPlugin.ALLOY_SMELTING_TYPE; }
        @Override public Component getTitle() { return Component.translatable("jei.aioterminalmod.alloy_smelting"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 154; }
        @Override public int getHeight() { return 52; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, AlloySmeltingRecipe recipe, IFocusGroup focuses) {
            List<SizedIngredient> ins = recipe.getIngredients();
            for (int i = 0; i < ins.size() && i < 3; i++) {
                addSizedInput(builder, 6 + i * 20, 16, ins.get(i));
            }
            builder.addOutputSlot(104, 16).addItemStack(recipe.createResult()).setOutputSlotBackground();
            recipe.getByproduct().ifPresent(byp -> addChanceOutput(builder, 128, 16, byp));
        }

        @Override
        public void draw(AlloySmeltingRecipe recipe, IRecipeSlotsView view, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 72, 16);
            drawInfoText(graphics, 72, recipe.getEnergy(), recipe.getProcessingTime(), recipe.getMinTier());
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, AlloySmeltingRecipe recipe, IRecipeSlotsView view, double mouseX, double mouseY) {
            if (mouseX >= 70 && mouseX < 98 && mouseY >= 12 && mouseY < 48) {
                addMachineTooltip(tooltip, "Alloy Smelting", recipe.getProcessingTime(), recipe.getEnergy(), recipe.getMinTier());
            }
        }
    }

    // ==================== 2. LIQUID MIXER ====================
    public static class LiquidMixingCategory implements IRecipeCategory<LiquidMixingRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated arrow;

        public LiquidMixingCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.LIQUID_MIXER).get(MachineTier.BASIC).get());
            this.arrow = guiHelper.createAnimatedRecipeArrow(100);
        }

        @Override public IRecipeType<LiquidMixingRecipe> getRecipeType() { return TerminalJeiPlugin.LIQUID_MIXING_TYPE; }
        @Override public Component getTitle() { return Component.translatable("jei.aioterminalmod.liquid_mixing"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 160; }
        @Override public int getHeight() { return 54; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, LiquidMixingRecipe recipe, IFocusGroup focuses) {
            List<SizedFluidIngredient> fIns = recipe.getFluidInputs();
            for (int i = 0; i < fIns.size() && i < 2; i++) {
                addFluidInput(builder, 6 + i * 18, 5, fIns.get(i));
            }
            List<SizedIngredient> iIns = recipe.getItemInputs();
            for (int i = 0; i < iIns.size() && i < 2; i++) {
                addSizedInput(builder, 46, 6 + i * 22, iIns.get(i));
            }
            if (!recipe.getFluidOutput().isEmpty()) {
                addFluidOutput(builder, 108, 5, recipe.getFluidOutput());
            }
            ItemStack outItem = recipe.createItemOutput();
            if (!outItem.isEmpty()) {
                builder.addOutputSlot(130, 18).addItemStack(outItem).setOutputSlotBackground();
            }
        }

        @Override
        public void draw(LiquidMixingRecipe recipe, IRecipeSlotsView view, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 74, 18);
            drawInfoText(graphics, 74, recipe.getEnergy(), recipe.getProcessingTime(), recipe.getMinTier());
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, LiquidMixingRecipe recipe, IRecipeSlotsView view, double mouseX, double mouseY) {
            if (mouseX >= 72 && mouseX < 100 && mouseY >= 14 && mouseY < 50) {
                addMachineTooltip(tooltip, "Liquid Mixing", recipe.getProcessingTime(), recipe.getEnergy(), recipe.getMinTier());
            }
        }
    }

    // ==================== 3. CENTRIFUGE ====================
    public static class CentrifugingCategory implements IRecipeCategory<CentrifugingRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated arrow;

        public CentrifugingCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.CENTRIFUGE).get(MachineTier.BASIC).get());
            this.arrow = guiHelper.createAnimatedRecipeArrow(110);
        }

        @Override public IRecipeType<CentrifugingRecipe> getRecipeType() { return TerminalJeiPlugin.CENTRIFUGING_TYPE; }
        @Override public Component getTitle() { return Component.translatable("jei.aioterminalmod.centrifuging"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 166; }
        @Override public int getHeight() { return 54; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, CentrifugingRecipe recipe, IFocusGroup focuses) {
            recipe.getFluidInput().ifPresent(fi -> addFluidInput(builder, 6, 5, fi));
            recipe.getItemInput().ifPresent(ii -> addSizedInput(builder, 26, 18, ii));

            List<ChanceOutput> itemOuts = recipe.getItemOutputs();
            int[][] outCoords = {{84, 6}, {104, 6}, {94, 28}};
            for (int i = 0; i < itemOuts.size() && i < 3; i++) {
                addChanceOutput(builder, outCoords[i][0], outCoords[i][1], itemOuts.get(i));
            }
            List<FluidStack> fluidOuts = recipe.getFluidOutputs();
            for (int i = 0; i < fluidOuts.size() && i < 2; i++) {
                addFluidOutput(builder, 128 + i * 18, 5, fluidOuts.get(i));
            }
        }

        @Override
        public void draw(CentrifugingRecipe recipe, IRecipeSlotsView view, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 52, 18);
            drawInfoText(graphics, 52, recipe.getEnergy(), recipe.getProcessingTime(), recipe.getMinTier());
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, CentrifugingRecipe recipe, IRecipeSlotsView view, double mouseX, double mouseY) {
            if (mouseX >= 50 && mouseX < 78 && mouseY >= 14 && mouseY < 50) {
                addMachineTooltip(tooltip, "Centrifuging", recipe.getProcessingTime(), recipe.getEnergy(), recipe.getMinTier());
            }
        }
    }

    // ==================== 4. CRYSTALLIZER ====================
    public static class CrystallizingCategory implements IRecipeCategory<CrystallizingRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated arrow;

        public CrystallizingCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.CRYSTALLIZER).get(MachineTier.BASIC).get());
            this.arrow = guiHelper.createAnimatedRecipeArrow(140);
        }

        @Override public IRecipeType<CrystallizingRecipe> getRecipeType() { return TerminalJeiPlugin.CRYSTALLIZING_TYPE; }
        @Override public Component getTitle() { return Component.translatable("jei.aioterminalmod.crystallizing"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 142; }
        @Override public int getHeight() { return 54; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, CrystallizingRecipe recipe, IFocusGroup focuses) {
            addFluidInput(builder, 10, 5, recipe.getFluidInput());
            List<SizedIngredient> ins = recipe.getItemInputs();
            for (int i = 0; i < ins.size() && i < 2; i++) {
                addSizedInput(builder, 34, 6 + i * 22, ins.get(i));
            }
            builder.addOutputSlot(108, 18).addItemStack(recipe.createResult()).setOutputSlotBackground();
        }

        @Override
        public void draw(CrystallizingRecipe recipe, IRecipeSlotsView view, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 66, 18);
            drawInfoText(graphics, 66, recipe.getEnergy(), recipe.getProcessingTime(), recipe.getMinTier());
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, CrystallizingRecipe recipe, IRecipeSlotsView view, double mouseX, double mouseY) {
            if (mouseX >= 64 && mouseX < 92 && mouseY >= 14 && mouseY < 50) {
                addMachineTooltip(tooltip, "Crystallizing", recipe.getProcessingTime(), recipe.getEnergy(), recipe.getMinTier());
            }
        }
    }

    // ==================== 5. SLICER ====================
    public static class SlicingCategory implements IRecipeCategory<SlicingRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated arrow;

        public SlicingCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.SLICER).get(MachineTier.BASIC).get());
            this.arrow = guiHelper.createAnimatedRecipeArrow(90);
        }

        @Override public IRecipeType<SlicingRecipe> getRecipeType() { return TerminalJeiPlugin.SLICING_TYPE; }
        @Override public Component getTitle() { return Component.translatable("jei.aioterminalmod.slicing"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 126; }
        @Override public int getHeight() { return 50; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, SlicingRecipe recipe, IFocusGroup focuses) {
            addSizedInput(builder, 14, 15, recipe.getInput());
            builder.addOutputSlot(88, 15).addItemStack(recipe.createResult()).setOutputSlotBackground();
        }

        @Override
        public void draw(SlicingRecipe recipe, IRecipeSlotsView view, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 48, 15);
            drawInfoText(graphics, 48, recipe.getEnergy(), recipe.getProcessingTime(), recipe.getMinTier());
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, SlicingRecipe recipe, IRecipeSlotsView view, double mouseX, double mouseY) {
            if (mouseX >= 46 && mouseX < 74 && mouseY >= 11 && mouseY < 47) {
                addMachineTooltip(tooltip, "Precision Slicing", recipe.getProcessingTime(), recipe.getEnergy(), recipe.getMinTier());
            }
        }
    }

    // ==================== 6. ELECTROLYZER ====================
    public static class ElectrolyzingCategory implements IRecipeCategory<ElectrolyzingRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated arrow;

        public ElectrolyzingCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.ELECTROLYZER).get(MachineTier.BASIC).get());
            this.arrow = guiHelper.createAnimatedRecipeArrow(110);
        }

        @Override public IRecipeType<ElectrolyzingRecipe> getRecipeType() { return TerminalJeiPlugin.ELECTROLYZING_TYPE; }
        @Override public Component getTitle() { return Component.translatable("jei.aioterminalmod.electrolyzing"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 166; }
        @Override public int getHeight() { return 54; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ElectrolyzingRecipe recipe, IFocusGroup focuses) {
            recipe.getFluidInput().ifPresent(fi -> addFluidInput(builder, 6, 5, fi));
            recipe.getItemInput().ifPresent(ii -> addSizedInput(builder, 26, 18, ii));

            List<ChanceOutput> itemOuts = recipe.getItemOutputs();
            for (int i = 0; i < itemOuts.size() && i < 2; i++) {
                addChanceOutput(builder, 88, 6 + i * 22, itemOuts.get(i));
            }
            List<FluidStack> fluidOuts = recipe.getFluidOutputs();
            for (int i = 0; i < fluidOuts.size() && i < 2; i++) {
                addFluidOutput(builder, 118 + i * 22, 5, fluidOuts.get(i));
            }
        }

        @Override
        public void draw(ElectrolyzingRecipe recipe, IRecipeSlotsView view, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 54, 18);
            drawInfoText(graphics, 54, recipe.getEnergy(), recipe.getProcessingTime(), recipe.getMinTier());
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, ElectrolyzingRecipe recipe, IRecipeSlotsView view, double mouseX, double mouseY) {
            if (mouseX >= 52 && mouseX < 80 && mouseY >= 14 && mouseY < 50) {
                addMachineTooltip(tooltip, "Electrolyzing", recipe.getProcessingTime(), recipe.getEnergy(), recipe.getMinTier());
            }
        }
    }

    // ==================== 7. DISTILLATION REFINERY ====================
    public static class DistillingCategory implements IRecipeCategory<DistillingRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated arrow;

        public DistillingCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.DISTILLATION_REFINERY).get(MachineTier.BASIC).get());
            this.arrow = guiHelper.createAnimatedRecipeArrow(120);
        }

        @Override public IRecipeType<DistillingRecipe> getRecipeType() { return TerminalJeiPlugin.DISTILLING_TYPE; }
        @Override public Component getTitle() { return Component.translatable("jei.aioterminalmod.distilling"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 166; }
        @Override public int getHeight() { return 54; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, DistillingRecipe recipe, IFocusGroup focuses) {
            addFluidInput(builder, 10, 5, recipe.getFluidInput());
            List<FluidStack> fluidOuts = recipe.getFluidOutputs();
            for (int i = 0; i < fluidOuts.size() && i < 3; i++) {
                addFluidOutput(builder, 72 + i * 20, 5, fluidOuts.get(i));
            }
            recipe.getByproduct().ifPresent(byp -> addChanceOutput(builder, 138, 18, byp));
        }

        @Override
        public void draw(DistillingRecipe recipe, IRecipeSlotsView view, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 36, 18);
            drawInfoText(graphics, 36, recipe.getEnergy(), recipe.getProcessingTime(), recipe.getMinTier());
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, DistillingRecipe recipe, IRecipeSlotsView view, double mouseX, double mouseY) {
            if (mouseX >= 34 && mouseX < 62 && mouseY >= 14 && mouseY < 50) {
                addMachineTooltip(tooltip, "Fractional Distillation", recipe.getProcessingTime(), recipe.getEnergy(), recipe.getMinTier());
            }
        }
    }

    public static class RoboticAssemblyCategory implements IRecipeCategory<com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe> {
        private final IDrawable icon;
        private final IDrawableAnimated arrow;
        private final Component title = Component.translatable("block.aioterminalmod.robotic_constructor_workstation");

        public RoboticAssemblyCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemLike(ModItems.ROBOTIC_CONSTRUCTOR_WORKSTATION_ITEM.get());
            this.arrow = guiHelper.createAnimatedRecipeArrow(120);
        }

        @Override public IRecipeType<com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe> getRecipeType() { return TerminalJeiPlugin.ROBOTIC_ASSEMBLY_TYPE; }
        @Override public Component getTitle() { return title; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 166; }
        @Override public int getHeight() { return 54; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe recipe, IFocusGroup focuses) {
            List<SizedIngredient> ings = recipe.getIngredients();
            for (int i = 0; i < ings.size() && i < 6; i++) {
                int col = i % 3;
                int row = i / 3;
                addSizedInput(builder, 8 + col * 20, 8 + row * 20, ings.get(i));
            }
            builder.addOutputSlot(128, 18).addItemStack(recipe.createResult()).setOutputSlotBackground();
        }

        @Override
        public void draw(com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe recipe, IRecipeSlotsView view, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 84, 18);
            Component fe = Component.literal(String.format("%,d FE", recipe.getEnergy())).withStyle(ChatFormatting.AQUA);
            graphics.text(Minecraft.getInstance().font, fe, 76, 40, 0xFF00E5FF, false);
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe recipe, IRecipeSlotsView view, double mouseX, double mouseY) {
            if (mouseX >= 80 && mouseX < 118 && mouseY >= 14 && mouseY < 50) {
                tooltip.add(Component.literal("Robotic Constructor Workstation").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                tooltip.add(Component.literal(String.format("• Energy: %,d FE", recipe.getEnergy())).withStyle(ChatFormatting.AQUA));
                tooltip.add(Component.literal(String.format("• Time: %.1fs (%d ticks)", recipe.getProcessingTime() / 20.0, recipe.getProcessingTime())).withStyle(ChatFormatting.GREEN));
            }
        }
    }
}
