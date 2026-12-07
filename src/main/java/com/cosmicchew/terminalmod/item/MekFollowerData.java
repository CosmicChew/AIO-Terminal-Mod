package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Persistent item DataComponent stored on {@link MekFollowerItem} stacks, preserving stored FE,
 * command mode, PvP guard flag, owner UUID, custom name, linked terminal, and full 26-slot inventory.
 */
public record MekFollowerData(
        int energy,
        int commandMode,
        boolean pvpGuard,
        Optional<String> ownerUuid,
        Optional<String> customName,
        Optional<BlockPos> terminalPos,
        Optional<String> terminalDim,
        Optional<GlobalPos> chargePadPos,
        List<ItemStack> inventory
) {
    public static final int INVENTORY_SIZE = 26;

    public static final MekFollowerData EMPTY = new MekFollowerData(
            0, 0, false, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), List.of()
    );

    public static final Codec<MekFollowerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("energy", 0).forGetter(MekFollowerData::energy),
            Codec.INT.optionalFieldOf("command_mode", 0).forGetter(MekFollowerData::commandMode),
            Codec.BOOL.optionalFieldOf("pvp_guard", false).forGetter(MekFollowerData::pvpGuard),
            Codec.STRING.optionalFieldOf("owner_uuid").forGetter(MekFollowerData::ownerUuid),
            Codec.STRING.optionalFieldOf("custom_name").forGetter(MekFollowerData::customName),
            BlockPos.CODEC.optionalFieldOf("terminal_pos").forGetter(MekFollowerData::terminalPos),
            Codec.STRING.optionalFieldOf("terminal_dim").forGetter(MekFollowerData::terminalDim),
            GlobalPos.CODEC.optionalFieldOf("charge_pad_pos").forGetter(MekFollowerData::chargePadPos),
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("inventory", List.of()).forGetter(MekFollowerData::inventory)
    ).apply(instance, MekFollowerData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, MekFollowerData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MekFollowerData decode(RegistryFriendlyByteBuf buf) {
            int energy = ByteBufCodecs.VAR_INT.decode(buf);
            int mode = ByteBufCodecs.VAR_INT.decode(buf);
            boolean pvpGuard = ByteBufCodecs.BOOL.decode(buf);
            Optional<String> owner = ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).decode(buf);
            Optional<String> name = ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).decode(buf);
            Optional<BlockPos> tPos = ByteBufCodecs.optional(BlockPos.STREAM_CODEC).decode(buf);
            Optional<String> tDim = ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).decode(buf);
            Optional<GlobalPos> padPos = ByteBufCodecs.optional(GlobalPos.STREAM_CODEC).decode(buf);
            int count = Math.min(INVENTORY_SIZE, Math.max(0, ByteBufCodecs.VAR_INT.decode(buf)));
            List<ItemStack> inv = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                inv.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            }
            return new MekFollowerData(energy, mode, pvpGuard, owner, name, tPos, tDim, padPos, inv);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, MekFollowerData val) {
            ByteBufCodecs.VAR_INT.encode(buf, val.energy());
            ByteBufCodecs.VAR_INT.encode(buf, val.commandMode());
            ByteBufCodecs.BOOL.encode(buf, val.pvpGuard());
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).encode(buf, val.ownerUuid());
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).encode(buf, val.customName());
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC).encode(buf, val.terminalPos());
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).encode(buf, val.terminalDim());
            ByteBufCodecs.optional(GlobalPos.STREAM_CODEC).encode(buf, val.chargePadPos());
            List<ItemStack> inv = val.inventory();
            int count = Math.min(INVENTORY_SIZE, inv.size());
            ByteBufCodecs.VAR_INT.encode(buf, count);
            for (int i = 0; i < count; i++) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, inv.get(i));
            }
        }
    };

    public MekFollowerData withTerminal(BlockPos pos, String dim) {
        return new MekFollowerData(energy, commandMode, pvpGuard, ownerUuid, customName,
                Optional.of(pos.immutable()), Optional.of(dim), chargePadPos, inventory);
    }

    public MekFollowerData withChargePad(GlobalPos padPos) {
        return new MekFollowerData(energy, commandMode, pvpGuard, ownerUuid, customName,
                terminalPos, terminalDim, Optional.of(padPos), inventory);
    }

    public Optional<MindChipType> getInstalledChipType() {
        if (inventory.size() > 6) {
            ItemStack chipStack = inventory.get(6);
            if (!chipStack.isEmpty() && chipStack.getItem() instanceof MindChipItem chip) {
                return Optional.of(chip.getChipType());
            }
        }
        return Optional.empty();
    }
}
