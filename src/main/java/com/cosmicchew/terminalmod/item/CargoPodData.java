package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Persistent item & fluid payload stored inside a {@link TitaniumCargoPodItem}.
 */
public record CargoPodData(
        List<ItemStack> items,
        FluidStack fluid
) {
    public static final int MAX_ITEM_SLOTS = 27;
    public static final int MAX_FLUID_AMOUNT = 16_000;

    public static final CargoPodData EMPTY = new CargoPodData(List.of(), FluidStack.EMPTY);

    public static final Codec<CargoPodData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(CargoPodData::items),
            FluidStack.OPTIONAL_CODEC.optionalFieldOf("fluid", FluidStack.EMPTY).forGetter(CargoPodData::fluid)
    ).apply(instance, CargoPodData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CargoPodData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), CargoPodData::items,
            FluidStack.OPTIONAL_STREAM_CODEC, CargoPodData::fluid,
            CargoPodData::new
    );

    public int nonEmptySlotCount() {
        int c = 0;
        for (ItemStack s : items) {
            if (!s.isEmpty()) c++;
        }
        return c;
    }

    public int totalItemCount() {
        int c = 0;
        for (ItemStack s : items) {
            if (!s.isEmpty()) c += s.getCount();
        }
        return c;
    }

    public boolean isEmpty() {
        return nonEmptySlotCount() == 0 && fluid.isEmpty();
    }

    public boolean isFull() {
        boolean itemsFull = items.size() >= MAX_ITEM_SLOTS && items.stream().noneMatch(ItemStack::isEmpty);
        boolean fluidFull = fluid.getAmount() >= MAX_FLUID_AMOUNT;
        return itemsFull || fluidFull;
    }
}
