package com.cosmicchew.terminalmod.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Item output paired with a drop probability in (0, 1].
 */
public record ChanceOutput(ItemStackTemplate item, float chance) {
    public static final Codec<ChanceOutput> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStackTemplate.CODEC.fieldOf("item").forGetter(ChanceOutput::item),
            Codec.FLOAT.optionalFieldOf("chance", 1.0F).forGetter(ChanceOutput::chance)
    ).apply(instance, ChanceOutput::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChanceOutput> STREAM_CODEC = StreamCodec.composite(
            ItemStackTemplate.STREAM_CODEC, ChanceOutput::item,
            ByteBufCodecs.FLOAT, ChanceOutput::chance,
            ChanceOutput::new
    );

    public ItemStack createStack() {
        return item.create();
    }

    public ItemStack roll(RandomSource random) {
        if (chance >= 1.0F || random.nextFloat() < chance) {
            return item.create();
        }
        return ItemStack.EMPTY;
    }
}
