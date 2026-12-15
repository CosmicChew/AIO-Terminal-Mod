package com.cosmicchew.terminalmod.compat.rei;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable REI DisplayCategory for AIO Terminal custom machines, crusher, robotic assembly, and mob grinding.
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
        return 64;
    }

    @Override
    public int getDisplayWidth(TerminalReiDisplay display) {
        return 164;
    }

    @Override
    public List<Widget> setupDisplay(TerminalReiDisplay display, Rectangle bounds) {
        List<Widget> widgets = new ArrayList<>();
        widgets.add(Widgets.createRecipeBase(bounds));

        int startX = bounds.x + 8;
        int startY = bounds.y + 10;

        List<EntryIngredient> inputs = display.getInputEntries();
        int inCols = inputs.size() > 3 ? 3 : Math.max(1, inputs.size());
        for (int i = 0; i < inputs.size() && i < 6; i++) {
            int col = i % inCols;
            int row = i / inCols;
            widgets.add(Widgets.createSlot(new Point(startX + col * 18, startY + row * 18))
                    .entries(inputs.get(i))
                    .markInput());
        }

        int arrowX = startX + Math.max(1, inCols) * 18 + 6;
        int arrowY = bounds.y + 18;
        widgets.add(Widgets.createArrow(new Point(arrowX, arrowY))
                .animationDurationTicks(Math.max(20, display.getProcessingTime())));

        int outX = arrowX + 28;
        List<EntryIngredient> outputs = display.getOutputEntries();
        for (int i = 0; i < outputs.size() && i < 4; i++) {
            int col = i % 2;
            int row = i / 2;
            widgets.add(Widgets.createSlot(new Point(outX + col * 18, startY + row * 18))
                    .entries(outputs.get(i))
                    .markOutput());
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
}
