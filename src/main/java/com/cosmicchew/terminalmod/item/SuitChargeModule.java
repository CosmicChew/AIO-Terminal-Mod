package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Independent modular charging tier installed on the AIO Mek Chestplate via DataComponent.
 */
public enum SuitChargeModule implements StringRepresentable {
    STANDARD("standard", "Standard [Charge Plate]", ChatFormatting.GRAY),
    SOLAR("solar", "Solar Charging Module", ChatFormatting.YELLOW),
    NUCLEAR("nuclear", "Nuclear Core Module", ChatFormatting.GREEN);

    public static final Codec<SuitChargeModule> CODEC = StringRepresentable.fromEnum(SuitChargeModule::values);
    public static final StreamCodec<ByteBuf, SuitChargeModule> STREAM_CODEC =
            ByteBufCodecs.idMapper(SuitChargeModule::byOrdinal, SuitChargeModule::ordinal);

    private final String serializedName;
    private final String displayName;
    private final ChatFormatting color;

    SuitChargeModule(String serializedName, String displayName, ChatFormatting color) {
        this.serializedName = serializedName;
        this.displayName = displayName;
        this.color = color;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ChatFormatting getColor() {
        return color;
    }

    /** Solar tier and higher (Solar, Nuclear) enable passive inventory power sharing. */
    public boolean supportsInventoryPowerSharing() {
        return this.ordinal() >= SOLAR.ordinal();
    }

    public static SuitChargeModule byOrdinal(int idx) {
        SuitChargeModule[] vals = values();
        return (idx >= 0 && idx < vals.length) ? vals[idx] : STANDARD;
    }
}
