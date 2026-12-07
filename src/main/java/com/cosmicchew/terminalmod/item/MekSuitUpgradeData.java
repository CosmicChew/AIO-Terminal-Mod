package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * Immutable DataComponent payload stored on {@link AioMekArmorItem} stacks tracking
 * which modular upgrade cards are installed, their ON/OFF toggle states,
 * the selected Speed Card multiplier (1x to 10x), the Sonar Pulse Card mode,
 * Flight Speed multiplier, and Telemetry Visor Target Mode.
 */
public record MekSuitUpgradeData(
        int installedMask,
        int enabledMask,
        int speedLevel,
        int sonarMode,
        int flightSpeedLevel,
        int telemetryTargetMode
) {
    public static final int MIN_SPEED = 1;
    public static final int MAX_SPEED = 10;
    public static final int DEFAULT_SPEED = 2;
    public static final int DEFAULT_FLIGHT_SPEED = 1;

    public static final MekSuitUpgradeData EMPTY = new MekSuitUpgradeData(
            0, 0, DEFAULT_SPEED, SonarPulseMode.OFF.ordinal(), DEFAULT_FLIGHT_SPEED, TelemetryTargetMode.ALL.ordinal());

    public static final Codec<MekSuitUpgradeData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("installed_mask", 0).forGetter(MekSuitUpgradeData::installedMask),
            Codec.INT.optionalFieldOf("enabled_mask", 0).forGetter(MekSuitUpgradeData::enabledMask),
            Codec.INT.optionalFieldOf("speed_level", DEFAULT_SPEED).forGetter(MekSuitUpgradeData::speedLevel),
            Codec.INT.optionalFieldOf("sonar_mode", SonarPulseMode.OFF.ordinal()).forGetter(MekSuitUpgradeData::sonarMode),
            Codec.INT.optionalFieldOf("flight_speed_level", DEFAULT_FLIGHT_SPEED).forGetter(MekSuitUpgradeData::flightSpeedLevel),
            Codec.INT.optionalFieldOf("telemetry_target_mode", TelemetryTargetMode.ALL.ordinal()).forGetter(MekSuitUpgradeData::telemetryTargetMode)
    ).apply(instance, MekSuitUpgradeData::new));

    public static final StreamCodec<ByteBuf, MekSuitUpgradeData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MekSuitUpgradeData::installedMask,
            ByteBufCodecs.VAR_INT, MekSuitUpgradeData::enabledMask,
            ByteBufCodecs.VAR_INT, MekSuitUpgradeData::speedLevel,
            ByteBufCodecs.VAR_INT, MekSuitUpgradeData::sonarMode,
            ByteBufCodecs.VAR_INT, MekSuitUpgradeData::flightSpeedLevel,
            ByteBufCodecs.VAR_INT, MekSuitUpgradeData::telemetryTargetMode,
            MekSuitUpgradeData::new
    );

    public MekSuitUpgradeData {
        int validBits = (1 << MekSuitUpgrade.COUNT) - 1;
        installedMask &= validBits;
        enabledMask &= installedMask;
        speedLevel = Mth.clamp(speedLevel, MIN_SPEED, MAX_SPEED);
        flightSpeedLevel = Mth.clamp(flightSpeedLevel, MIN_SPEED, MAX_SPEED);
        int maxSonar = SonarPulseMode.values().length - 1;
        sonarMode = Mth.clamp(sonarMode, 0, maxSonar);
        if ((installedMask & MekSuitUpgrade.SONAR_PULSE.bit()) == 0) {
            sonarMode = SonarPulseMode.OFF.ordinal();
        }
        int maxTelemetry = TelemetryTargetMode.values().length - 1;
        telemetryTargetMode = Mth.clamp(telemetryTargetMode, 0, maxTelemetry);
    }

    public boolean isInstalled(MekSuitUpgrade upgrade) {
        return (installedMask & upgrade.bit()) != 0;
    }

    public boolean isEnabled(MekSuitUpgrade upgrade) {
        if (!isInstalled(upgrade)) return false;
        if (upgrade == MekSuitUpgrade.SONAR_PULSE) {
            return getSonarPulseMode() != SonarPulseMode.OFF;
        }
        return (enabledMask & upgrade.bit()) != 0;
    }

    public SonarPulseMode getSonarPulseMode() {
        if (!isInstalled(MekSuitUpgrade.SONAR_PULSE)) {
            return SonarPulseMode.OFF;
        }
        return SonarPulseMode.fromOrdinal(sonarMode);
    }

    public TelemetryTargetMode getTelemetryTargetMode() {
        return TelemetryTargetMode.fromOrdinal(telemetryTargetMode);
    }

    public int installedCount() {
        return Integer.bitCount(installedMask);
    }

    public boolean isEmpty() {
        return installedMask == 0;
    }

    public MekSuitUpgradeData withInstalled(MekSuitUpgrade upgrade, boolean installed) {
        if (installed) {
            int newInstalled = installedMask | upgrade.bit();
            int newEnabled = enabledMask | upgrade.bit();
            int newSonar = sonarMode;
            if (upgrade == MekSuitUpgrade.SONAR_PULSE && newSonar == SonarPulseMode.OFF.ordinal()) {
                newSonar = SonarPulseMode.MOBS.ordinal();
            }
            return new MekSuitUpgradeData(newInstalled, newEnabled, speedLevel, newSonar, flightSpeedLevel, telemetryTargetMode);
        } else {
            int clearBit = ~upgrade.bit();
            int newSonar = (upgrade == MekSuitUpgrade.SONAR_PULSE) ? SonarPulseMode.OFF.ordinal() : sonarMode;
            int newTelemetry = (upgrade == MekSuitUpgrade.TELEMETRY_VISOR) ? TelemetryTargetMode.ALL.ordinal() : telemetryTargetMode;
            return new MekSuitUpgradeData(installedMask & clearBit, enabledMask & clearBit, speedLevel, newSonar, flightSpeedLevel, newTelemetry);
        }
    }

    public MekSuitUpgradeData withEnabled(MekSuitUpgrade upgrade, boolean enabled) {
        if (!isInstalled(upgrade)) {
            return this;
        }
        if (upgrade == MekSuitUpgrade.SONAR_PULSE) {
            SonarPulseMode mode = enabled
                    ? (getSonarPulseMode() == SonarPulseMode.OFF ? SonarPulseMode.MOBS : getSonarPulseMode())
                    : SonarPulseMode.OFF;
            return withSonarPulseMode(mode);
        }
        int newEnabled = enabled ? (enabledMask | upgrade.bit()) : (enabledMask & ~upgrade.bit());
        return new MekSuitUpgradeData(installedMask, newEnabled, speedLevel, sonarMode, flightSpeedLevel, telemetryTargetMode);
    }

    public MekSuitUpgradeData withToggled(MekSuitUpgrade upgrade) {
        return withEnabled(upgrade, !isEnabled(upgrade));
    }

    public MekSuitUpgradeData withSpeedLevel(int level) {
        return new MekSuitUpgradeData(installedMask, enabledMask, Mth.clamp(level, MIN_SPEED, MAX_SPEED), sonarMode, flightSpeedLevel, telemetryTargetMode);
    }

    public MekSuitUpgradeData withFlightSpeedLevel(int level) {
        return new MekSuitUpgradeData(installedMask, enabledMask, speedLevel, sonarMode, Mth.clamp(level, MIN_SPEED, MAX_SPEED), telemetryTargetMode);
    }

    public MekSuitUpgradeData withSonarPulseMode(SonarPulseMode mode) {
        if (!isInstalled(MekSuitUpgrade.SONAR_PULSE)) {
            return this;
        }
        SonarPulseMode safe = mode != null ? mode : SonarPulseMode.OFF;
        int newEnabled = safe != SonarPulseMode.OFF
                ? (enabledMask | MekSuitUpgrade.SONAR_PULSE.bit())
                : (enabledMask & ~MekSuitUpgrade.SONAR_PULSE.bit());
        return new MekSuitUpgradeData(installedMask, newEnabled, speedLevel, safe.ordinal(), flightSpeedLevel, telemetryTargetMode);
    }

    public MekSuitUpgradeData withTelemetryTargetMode(TelemetryTargetMode mode) {
        if (!isInstalled(MekSuitUpgrade.TELEMETRY_VISOR)) {
            return this;
        }
        TelemetryTargetMode safe = mode != null ? mode : TelemetryTargetMode.ALL;
        return new MekSuitUpgradeData(installedMask, enabledMask, speedLevel, sonarMode, flightSpeedLevel, safe.ordinal());
    }
}
