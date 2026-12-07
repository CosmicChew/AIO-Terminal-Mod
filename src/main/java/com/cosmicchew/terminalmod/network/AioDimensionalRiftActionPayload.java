package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioDimensionalRiftEntity;
import com.cosmicchew.terminalmod.init.ModEntities;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public record AioDimensionalRiftActionPayload(int action) implements CustomPacketPayload {
    public static final int ACTION_OPEN_RIFT = 0;
    public static final int ACTION_CYCLE_DIM = 1;
    public static final int ACTION_TOGGLE_DURATION = 2;

    public static final int RIFT_FE_COST_30S = 250_000;
    public static final int RIFT_FE_COST_45S = 350_000;

    private static final String[] TARGET_DIMS = {
            "minecraft:overworld",
            "minecraft:the_nether",
            "minecraft:the_end"
    };
    private static final String[] TARGET_NAMES = {
            "Overworld",
            "The Nether",
            "The End"
    };
    private static final Map<UUID, Integer> SELECTED_DIM = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> EXTENDED_DURATION = new ConcurrentHashMap<>();

    public static final Type<AioDimensionalRiftActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_dimensional_rift_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AioDimensionalRiftActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AioDimensionalRiftActionPayload::action,
            AioDimensionalRiftActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AioDimensionalRiftActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (!(sp.level() instanceof ServerLevel level)) return;

            ItemStack legs = sp.getItemBySlot(EquipmentSlot.LEGS);
            if (!(legs.getItem() instanceof AioMekArmorItem)
                    || !AioMekArmorItem.isUpgradeInstalled(sp, MekSuitUpgrade.DIMENSIONAL_RIFT)) {
                sp.sendOverlayMessage(Component.literal("Install AIO Dimensional Rift Chip in AIO Mek Leggings!")
                        .withStyle(ChatFormatting.RED));
                return;
            }
            if (!AioMekArmorItem.isUpgradeEnabledInSlot(sp, EquipmentSlot.LEGS, MekSuitUpgrade.DIMENSIONAL_RIFT)) {
                sp.sendOverlayMessage(Component.literal("AIO Dimensional Rift Chip is OFF in Suit Terminal.")
                        .withStyle(ChatFormatting.YELLOW));
                return;
            }

            if (payload.action() == ACTION_CYCLE_DIM) {
                int next = (SELECTED_DIM.getOrDefault(sp.getUUID(), 1) + 1) % TARGET_DIMS.length;
                SELECTED_DIM.put(sp.getUUID(), next);
                boolean ext = EXTENDED_DURATION.getOrDefault(sp.getUUID(), false);
                sp.sendOverlayMessage(Component.literal("AIO Rift Target: " + TARGET_NAMES[next]
                        + (ext ? " (45s / 350k FE)" : " (30s / 250k FE)"))
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
                return;
            }

            if (payload.action() == ACTION_TOGGLE_DURATION) {
                boolean nextExt = !EXTENDED_DURATION.getOrDefault(sp.getUUID(), false);
                EXTENDED_DURATION.put(sp.getUUID(), nextExt);
                sp.sendOverlayMessage(Component.literal(nextExt
                        ? "Rift Stabilization: Extended 45s (900t, 350,000 FE)"
                        : "Rift Stabilization: Standard 30s (600t, 250,000 FE)")
                        .withStyle(nextExt ? ChatFormatting.GOLD : ChatFormatting.AQUA));
                return;
            }

            if (payload.action() == ACTION_OPEN_RIFT) {
                int idx = SELECTED_DIM.getOrDefault(sp.getUUID(), 1);
                String targetDim = TARGET_DIMS[idx];
                if (level.dimension().identifier().toString().equals(targetDim)) {
                    idx = (idx + 1) % TARGET_DIMS.length;
                    targetDim = TARGET_DIMS[idx];
                }

                boolean ext = EXTENDED_DURATION.getOrDefault(sp.getUUID(), false);
                int feCost = ext ? RIFT_FE_COST_45S : RIFT_FE_COST_30S;
                int lifetime = ext ? AioDimensionalRiftEntity.EXTENDED_LIFETIME_TICKS : AioDimensionalRiftEntity.DEFAULT_LIFETIME_TICKS;

                if (!sp.getAbilities().instabuild) {
                    if (AioMekArmorItem.getTotalSuitEnergy(sp) < feCost) {
                        sp.sendOverlayMessage(Component.literal(String.format("Insufficient Suit FE (Requires %,d FE)", feCost))
                                .withStyle(ChatFormatting.RED));
                        return;
                    }
                    AioMekArmorItem.consumeSuitEnergy(sp, feCost);
                }

                Vec3 lookHoriz = Vec3.directionFromRotation(0.0F, sp.getYRot()).normalize().scale(2.5);
                Vec3 spawnPos = sp.position().add(lookHoriz);
                AioDimensionalRiftEntity rift = new AioDimensionalRiftEntity(ModEntities.AIO_DIMENSIONAL_RIFT.get(), level);
                rift.setPos(spawnPos.x, Math.floor(sp.getY()), spawnPos.z);
                rift.configure(targetDim, lifetime, sp.getYRot(), sp.getUUID());
                level.addFreshEntity(rift);

                level.playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.3F);
                sp.sendOverlayMessage(Component.literal("Dimensional Rift opened -> " + TARGET_NAMES[idx]
                        + (ext ? " (45.0s)" : " (30.0s)"))
                        .withStyle(ChatFormatting.AQUA));
            }
        });
    }
}
