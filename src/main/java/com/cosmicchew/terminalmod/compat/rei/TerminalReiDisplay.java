package com.cosmicchew.terminalmod.compat.rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Optional;

/**
 * Unified REI Display for all AIO Terminal custom machine, crusher, robotic assembly, and mob grinding recipes.
 */
public class TerminalReiDisplay extends BasicDisplay {
    private final Identifier categoryIdRaw;
    private final int processingTime;
    private final int energy;
    private final String extraLabel;

    public static final MapCodec<TerminalReiDisplay> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("category").forGetter(d -> d.categoryIdRaw),
            EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(BasicDisplay::getInputEntries),
            EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(BasicDisplay::getOutputEntries),
            Identifier.CODEC.optionalFieldOf("location").forGetter(BasicDisplay::getDisplayLocation),
            Codec.INT.optionalFieldOf("processing_time", 0).forGetter(TerminalReiDisplay::getProcessingTime),
            Codec.INT.optionalFieldOf("energy", 0).forGetter(TerminalReiDisplay::getEnergy),
            Codec.STRING.optionalFieldOf("extra_label", "").forGetter(TerminalReiDisplay::getExtraLabel)
    ).apply(instance, TerminalReiDisplay::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalReiDisplay> STREAM_CODEC = StreamCodec.of(
            (buf, d) -> {
                Identifier.STREAM_CODEC.encode(buf, d.categoryIdRaw);
                EntryIngredient.streamCodec().apply(ByteBufCodecs.list()).encode(buf, d.getInputEntries());
                EntryIngredient.streamCodec().apply(ByteBufCodecs.list()).encode(buf, d.getOutputEntries());
                ByteBufCodecs.optional(Identifier.STREAM_CODEC).encode(buf, d.getDisplayLocation());
                buf.writeVarInt(d.processingTime);
                buf.writeVarInt(d.energy);
                buf.writeUtf(d.extraLabel != null ? d.extraLabel : "", 128);
            },
            buf -> new TerminalReiDisplay(
                    Identifier.STREAM_CODEC.decode(buf),
                    EntryIngredient.streamCodec().apply(ByteBufCodecs.list()).decode(buf),
                    EntryIngredient.streamCodec().apply(ByteBufCodecs.list()).decode(buf),
                    ByteBufCodecs.optional(Identifier.STREAM_CODEC).decode(buf),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readUtf(128)
            )
    );

    public static final DisplaySerializer<TerminalReiDisplay> SERIALIZER = DisplaySerializer.of(CODEC, STREAM_CODEC);

    public TerminalReiDisplay(
            Identifier categoryIdRaw,
            List<EntryIngredient> inputs,
            List<EntryIngredient> outputs,
            Optional<Identifier> location,
            int processingTime,
            int energy,
            String extraLabel
    ) {
        super(inputs, outputs, location);
        this.categoryIdRaw = categoryIdRaw;
        this.processingTime = processingTime;
        this.energy = energy;
        this.extraLabel = extraLabel != null ? extraLabel : "";
    }

    public TerminalReiDisplay(
            CategoryIdentifier<TerminalReiDisplay> category,
            List<EntryIngredient> inputs,
            List<EntryIngredient> outputs,
            Optional<Identifier> location,
            int processingTime,
            int energy,
            String extraLabel
    ) {
        this(category.getIdentifier(), inputs, outputs, location, processingTime, energy, extraLabel);
    }

    public int getProcessingTime() {
        return processingTime;
    }

    public int getEnergy() {
        return energy;
    }

    public String getExtraLabel() {
        return extraLabel;
    }

    @Override
    public CategoryIdentifier<?> getCategoryIdentifier() {
        return CategoryIdentifier.of(categoryIdRaw);
    }

    @Override
    public DisplaySerializer<? extends me.shedaniel.rei.api.common.display.Display> getSerializer() {
        return SERIALIZER;
    }
}
