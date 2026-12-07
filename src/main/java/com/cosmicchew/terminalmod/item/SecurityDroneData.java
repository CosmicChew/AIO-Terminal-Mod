package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Persistent data stored on {@link AioSecurityDroneItem} stacks.
 */
public record SecurityDroneData(
        int mode, // 0 = Sentry + Repair, 1 = Sentry Only, 2 = Repair Only
        Optional<BlockPos> terminalPos,
        Optional<String> terminalDim,
        Optional<ItemStack> powerCell
) {
    public static final SecurityDroneData EMPTY = new SecurityDroneData(0, Optional.empty(), Optional.empty(), Optional.empty());

    public static SecurityDroneData createWithDefaultCell() {
        ItemStack cell = RobotPowerCellItem.createChargedCell(ModItems.HIGH_DENSITY_LI_ION_CELL.get());
        return new SecurityDroneData(0, Optional.empty(), Optional.empty(), Optional.of(cell));
    }

    public static final Codec<SecurityDroneData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("mode", 0).forGetter(SecurityDroneData::mode),
            BlockPos.CODEC.optionalFieldOf("terminal_pos").forGetter(SecurityDroneData::terminalPos),
            Codec.STRING.optionalFieldOf("terminal_dim").forGetter(SecurityDroneData::terminalDim),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("power_cell").forGetter(SecurityDroneData::powerCell)
    ).apply(instance, SecurityDroneData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SecurityDroneData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SecurityDroneData::mode,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), SecurityDroneData::terminalPos,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), SecurityDroneData::terminalDim,
            ByteBufCodecs.optional(ItemStack.OPTIONAL_STREAM_CODEC), SecurityDroneData::powerCell,
            SecurityDroneData::new
    );

    public SecurityDroneData withTerminal(BlockPos pos, String dim) {
        return new SecurityDroneData(mode, Optional.of(pos.immutable()), Optional.of(dim), powerCell);
    }
}
