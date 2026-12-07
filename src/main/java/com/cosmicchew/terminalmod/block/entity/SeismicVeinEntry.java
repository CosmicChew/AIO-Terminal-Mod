package com.cosmicchew.terminalmod.block.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Represents a clustered subsurface ore vein or Crude Oil pocket discovered by a Seismic Thumper.
 */
public record SeismicVeinEntry(
        BlockPos pos,
        int type, // 0 = Ore Vein, 1 = Crude Oil Pocket
        int count,
        String label
) {
    public static final int TYPE_ORE = 0;
    public static final int TYPE_OIL = 1;

    public static final Codec<SeismicVeinEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(SeismicVeinEntry::pos),
            Codec.INT.fieldOf("type").forGetter(SeismicVeinEntry::type),
            Codec.INT.fieldOf("count").forGetter(SeismicVeinEntry::count),
            Codec.STRING.fieldOf("label").forGetter(SeismicVeinEntry::label)
    ).apply(instance, SeismicVeinEntry::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SeismicVeinEntry> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SeismicVeinEntry::pos,
            ByteBufCodecs.VAR_INT, SeismicVeinEntry::type,
            ByteBufCodecs.VAR_INT, SeismicVeinEntry::count,
            ByteBufCodecs.STRING_UTF8, SeismicVeinEntry::label,
            SeismicVeinEntry::new
    );
}
