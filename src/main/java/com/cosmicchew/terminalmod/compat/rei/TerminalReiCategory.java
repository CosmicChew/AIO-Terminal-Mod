package com.cosmicchew.terminalmod.compat.rei;

import dev.architectury.fluid.FluidStack;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable REI DisplayCategory for AIO Terminal custom machines, crusher, robotic assembly, and mob grinding.
 * Renders dedicated cyan-bordered fluid tank slots with mB tooltips alongside standard item slots.
 */
public class TerminalReiCategory implements DisplayCategory<TerminalReiDisplay> {
    private final CategoryIdentifier<TerminalReiDisplay> id;
    private final Component title;
    private final Renderer icon;
    private final boolean isCrusher;

    public TerminalReiCategory(
            CategoryIdentifier<TerminalReiDisplay> id,
            String translationKey,
            ItemLike iconItem,
            boolean isCrusher
    ) {
        this.id = id;
        this.title = Component.translatable(translationKey);
        this.icon = EntryStacks.of(iconItem);
        this.isCrusher = isCrusher;
    }

    @Override
    public CategoryIdentifier<? extends TerminalReiDisplay> getCategoryIdentifier() {
        return id;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public Renderer getIcon() {
        return icon;
    }

    @Override
    public int getDisplayHeight() {
        return 68;
    }

    @Override
    public int getDisplayWidth(TerminalReiDisplay display) {
        return 172;
    }

    @Override
    public List<Widget> setupDisplay(TerminalReiDisplay display, Rectangle bounds) {
        List<Widget> widgets = new ArrayList<>();
        widgets.add(Widgets.createRecipeBase(bounds));

        List<EntryIngredient> fluidIns = new ArrayList<>();
        List<EntryIngredient> itemIns = new ArrayList<>();
        for (EntryIngredient ing : display.getInputEntries()) {
            if (isFluidIngredient(ing)) {
                fluidIns.add(ing);
            } else {
                itemIns.add(ing);
            }
        }

        List<EntryIngredient> fluidOuts = new ArrayList<>();
        List<EntryIngredient> itemOuts = new ArrayList<>();
        for (EntryIngredient ing : display.getOutputEntries()) {
            if (isFluidIngredient(ing)) {
                fluidOuts.add(ing);
            } else {
                itemOuts.add(ing);
            }
        }

        int curX = bounds.x + 8;
        int topY = bounds.y + 8;

        // Input Fluid Tanks (cyan-teal tank frame + mB tooltip)
        for (int i = 0; i < fluidIns.size() && i < 2; i++) {
            addFluidTankSlot(widgets, curX, topY, fluidIns.get(i), true);
            curX += 20;
        }

        // Input Item Slots
        int inCols = itemIns.size() > 3 ? 3 : Math.max(1, itemIns.size());
        if (!itemIns.isEmpty()) {
            for (int i = 0; i < itemIns.size() && i < 6; i++) {
                int col = i % inCols;
                int row = i / inCols;
                widgets.add(Widgets.createSlot(new Point(curX + col * 18, topY + row * 18))
                        .entries(itemIns.get(i))
                        .markInput());
            }
            curX += inCols * 18;
        }

        int arrowX = curX + 4;
        int arrowY = bounds.y + 18;
        widgets.add(Widgets.createArrow(new Point(arrowX, arrowY))
                .animationDurationTicks(Math.max(20, display.getProcessingTime())));

        int outX = arrowX + 28;
        // Output Item Slots
        if (!itemOuts.isEmpty()) {
            for (int i = 0; i < itemOuts.size() && i < 2; i++) {
                widgets.add(Widgets.createSlot(new Point(outX, topY + i * 18))
                        .entries(itemOuts.get(i))
                        .markOutput());
            }
            outX += 20;
        }

        // Output Fluid Tanks
        for (int i = 0; i < fluidOuts.size() && i < 3; i++) {
            addFluidTankSlot(widgets, outX, topY, fluidOuts.get(i), false);
            outX += 20;
        }

        StringBuilder info = new StringBuilder();
        if (display.getEnergy() > 0) {
            if (isCrusher) {
                info.append(String.format(Locale.US, "%d PSI", display.getEnergy()));
            } else if (id.equals(TerminalReiCommonPlugin.ESSENCE_CHAMBER)) {
                info.append(String.format(Locale.US, "%d XP", display.getEnergy()));
            } else {
                info.append(String.format(Locale.US, "%,d FE", display.getEnergy()));
            }
        }
        if (display.getProcessingTime() > 0) {
            if (!info.isEmpty()) info.append(" | ");
            info.append(String.format(Locale.US, "%.1fs", display.getProcessingTime() / 20.0));
        }
        if (!display.getExtraLabel().isEmpty()) {
            if (!info.isEmpty()) info.append(" | ");
            info.append(display.getExtraLabel());
        }

        if (!info.isEmpty()) {
            widgets.add(Widgets.createLabel(new Point(bounds.x + 8, bounds.getMaxY() - 13), Component.literal(info.toString()))
                    .noShadow()
                    .leftAligned()
                    .color(0xFF3F3F3F, 0xFFBBBBBB));
        }

        return widgets;
    }

    private static boolean isFluidIngredient(EntryIngredient ing) {
        return ing != null && !ing.isEmpty() && ing.get(0).getType() == VanillaEntryTypes.FLUID;
    }

    private static void addFluidTankSlot(
            List<Widget> widgets,
            int x,
            int y,
            EntryIngredient ing,
            boolean isInput
    ) {
        // Metallic cyan-teal tank frame matching AIO Terminal 1.1.0 aesthetic
        widgets.add(Widgets.createDrawableWidget((graphics, mouseX, mouseY, delta) -> {
            graphics.fill(x - 1, y - 1, x + 17, y + 37, 0xFF0B121B);
            graphics.fill(x - 1, y - 1, x + 17, y, 0xFF00E5FF);
            graphics.fill(x - 1, y + 36, x + 17, y + 37, 0xFF283748);
            graphics.fill(x - 1, y, x, y + 36, 0xFF283748);
            graphics.fill(x + 16, y, x + 17, y + 36, 0xFF283748);
        }));

        List<EntryStack<?>> withTooltip = new ArrayList<>(ing.size());
        for (EntryStack<?> es : ing) {
            if (es.getType() == VanillaEntryTypes.FLUID) {
                FluidStack fs = es.castValue();
                long mb = fs.getAmount();
                withTooltip.add(es.copy().tooltip(Component.translatable(
                        "rei.tooltip.aioterminalmod.fluid_amount",
                        String.format(Locale.US, "%,d", mb)
                ).withStyle(ChatFormatting.AQUA)));
            } else {
                withTooltip.add(es);
            }
        }

        Slot slot = Widgets.createSlot(new Rectangle(x, y + 10, 16, 16))
                .entries(EntryIngredient.of(withTooltip))
                .disableBackground();
        if (isInput) {
            slot.markInput();
        } else {
            slot.markOutput();
        }
        widgets.add(slot);
    }
}
