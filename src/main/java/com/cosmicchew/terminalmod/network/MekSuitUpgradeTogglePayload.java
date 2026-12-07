package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.item.SonarPulseMode;
import com.cosmicchew.terminalmod.item.TelemetryTargetMode;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S payload sent from the AIO Mek Suit Terminal left-side modular adjustment rail
 * to toggle installed suit upgrade cards ON/OFF or adjust Speed Card scaling (1x..10x).
 */
public record MekSuitUpgradeTogglePayload(int upgradeOrdinal, int action, int value) implements CustomPacketPayload {
    public static final int ACTION_TOGGLE = 0;
    public static final int ACTION_SET_SPEED = 1;
    public static final int ACTION_SET_SONAR_MODE = 2;
    public static final int ACTION_SET_FLIGHT_SPEED = 3;
    public static final int ACTION_SET_TELEMETRY_TARGET = 4;

    public static final Type<MekSuitUpgradeTogglePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_suit_upgrade_toggle"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MekSuitUpgradeTogglePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, MekSuitUpgradeTogglePayload::upgradeOrdinal,
                    ByteBufCodecs.VAR_INT, MekSuitUpgradeTogglePayload::action,
                    ByteBufCodecs.VAR_INT, MekSuitUpgradeTogglePayload::value,
                    MekSuitUpgradeTogglePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MekSuitUpgradeTogglePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player == null) return;

            if (payload.action == ACTION_TOGGLE) {
                MekSuitUpgrade upgrade = MekSuitUpgrade.fromOrdinal(payload.upgradeOrdinal);
                if (upgrade != null) {
                    AioMekArmorItem.toggleSuitUpgrade(player, upgrade);
                }
            } else if (payload.action == ACTION_SET_SPEED) {
                AioMekArmorItem.setSuitSpeedLevel(player, payload.value);
            } else if (payload.action == ACTION_SET_SONAR_MODE) {
                AioMekArmorItem.setSonarPulseMode(player, SonarPulseMode.fromOrdinal(payload.value));
            } else if (payload.action == ACTION_SET_FLIGHT_SPEED) {
                AioMekArmorItem.setSuitFlightSpeedLevel(player, payload.value);
            } else if (payload.action == ACTION_SET_TELEMETRY_TARGET) {
                AioMekArmorItem.setTelemetryTargetMode(player, TelemetryTargetMode.fromOrdinal(payload.value));
            }
        });
    }
}
