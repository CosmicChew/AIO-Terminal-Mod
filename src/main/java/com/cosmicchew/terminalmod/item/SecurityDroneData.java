package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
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
        int flightMode, // 0 = Guard/Patrol, 1 = Follow Owner, 2 = Hover Overwatch, 3 = Return to Pad
        Optional<BlockPos> terminalPos,
        Optional<String> terminalDim,
        Optional<GlobalPos> chargePadPos,
        Optional<ItemStack> powerCell,
        Optional<String> customName,
        int patrolRadius,
        int hoverAltitude,
        boolean sonarHighlight,
        boolean alertNotifications,
        boolean pvpAlert,
        int accessLock, // 0 = OWNER_ONLY, 1 = TEAM_LOCKED, 2 = PUBLIC
        float hoverYaw,
        float hoverPitch
) {
    public static final int DEFAULT_PATROL_RADIUS = 32;
    public static final int DEFAULT_HOVER_ALTITUDE = 4;

    public static final SecurityDroneData EMPTY = new SecurityDroneData(
            0, 0,
            Optional.empty(), Optional.empty(), Optional.empty(),
            Optional.empty(), Optional.empty(),
            DEFAULT_PATROL_RADIUS, DEFAULT_HOVER_ALTITUDE,
            true, true, false, 0,
            0.0F, 0.0F
    );

    public static SecurityDroneData createWithDefaultCell() {
        ItemStack cell = RobotPowerCellItem.createChargedCell(ModItems.HIGH_DENSITY_LI_ION_CELL.get());
        return new SecurityDroneData(
                0, 0,
                Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(cell), Optional.empty(),
                DEFAULT_PATROL_RADIUS, DEFAULT_HOVER_ALTITUDE,
                true, true, false, 0,
                0.0F, 0.0F
        );
    }

    public static final Codec<SecurityDroneData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("mode", 0).forGetter(SecurityDroneData::mode),
            Codec.INT.optionalFieldOf("flight_mode", 0).forGetter(SecurityDroneData::flightMode),
            BlockPos.CODEC.optionalFieldOf("terminal_pos").forGetter(SecurityDroneData::terminalPos),
            Codec.STRING.optionalFieldOf("terminal_dim").forGetter(SecurityDroneData::terminalDim),
            GlobalPos.CODEC.optionalFieldOf("charge_pad_pos").forGetter(SecurityDroneData::chargePadPos),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("power_cell").forGetter(SecurityDroneData::powerCell),
            Codec.STRING.optionalFieldOf("custom_name").forGetter(SecurityDroneData::customName),
            Codec.INT.optionalFieldOf("patrol_radius", DEFAULT_PATROL_RADIUS).forGetter(SecurityDroneData::patrolRadius),
            Codec.INT.optionalFieldOf("hover_altitude", DEFAULT_HOVER_ALTITUDE).forGetter(SecurityDroneData::hoverAltitude),
            Codec.BOOL.optionalFieldOf("sonar_highlight", true).forGetter(SecurityDroneData::sonarHighlight),
            Codec.BOOL.optionalFieldOf("alert_notifications", true).forGetter(SecurityDroneData::alertNotifications),
            Codec.BOOL.optionalFieldOf("pvp_alert", false).forGetter(SecurityDroneData::pvpAlert),
            Codec.INT.optionalFieldOf("access_lock", 0).forGetter(SecurityDroneData::accessLock),
            Codec.FLOAT.optionalFieldOf("hover_yaw", 0.0F).forGetter(SecurityDroneData::hoverYaw),
            Codec.FLOAT.optionalFieldOf("hover_pitch", 0.0F).forGetter(SecurityDroneData::hoverPitch)
    ).apply(instance, SecurityDroneData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SecurityDroneData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SecurityDroneData decode(RegistryFriendlyByteBuf buf) {
            int mode = ByteBufCodecs.VAR_INT.decode(buf);
            int flightMode = ByteBufCodecs.VAR_INT.decode(buf);
            Optional<BlockPos> tPos = ByteBufCodecs.optional(BlockPos.STREAM_CODEC).decode(buf);
            Optional<String> tDim = ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).decode(buf);
            Optional<GlobalPos> padPos = ByteBufCodecs.optional(GlobalPos.STREAM_CODEC).decode(buf);
            Optional<ItemStack> cell = ByteBufCodecs.optional(ItemStack.OPTIONAL_STREAM_CODEC).decode(buf);
            Optional<String> name = ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).decode(buf);
            int radius = ByteBufCodecs.VAR_INT.decode(buf);
            int alt = ByteBufCodecs.VAR_INT.decode(buf);
            boolean sonar = ByteBufCodecs.BOOL.decode(buf);
            boolean alerts = ByteBufCodecs.BOOL.decode(buf);
            boolean pvp = ByteBufCodecs.BOOL.decode(buf);
            int lock = ByteBufCodecs.VAR_INT.decode(buf);
            float yaw = ByteBufCodecs.FLOAT.decode(buf);
            float pitch = ByteBufCodecs.FLOAT.decode(buf);
            return new SecurityDroneData(mode, flightMode, tPos, tDim, padPos, cell, name,
                    radius, alt, sonar, alerts, pvp, lock, yaw, pitch);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, SecurityDroneData val) {
            ByteBufCodecs.VAR_INT.encode(buf, val.mode());
            ByteBufCodecs.VAR_INT.encode(buf, val.flightMode());
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC).encode(buf, val.terminalPos());
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).encode(buf, val.terminalDim());
            ByteBufCodecs.optional(GlobalPos.STREAM_CODEC).encode(buf, val.chargePadPos());
            ByteBufCodecs.optional(ItemStack.OPTIONAL_STREAM_CODEC).encode(buf, val.powerCell());
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8).encode(buf, val.customName());
            ByteBufCodecs.VAR_INT.encode(buf, val.patrolRadius());
            ByteBufCodecs.VAR_INT.encode(buf, val.hoverAltitude());
            ByteBufCodecs.BOOL.encode(buf, val.sonarHighlight());
            ByteBufCodecs.BOOL.encode(buf, val.alertNotifications());
            ByteBufCodecs.BOOL.encode(buf, val.pvpAlert());
            ByteBufCodecs.VAR_INT.encode(buf, val.accessLock());
            ByteBufCodecs.FLOAT.encode(buf, val.hoverYaw());
            ByteBufCodecs.FLOAT.encode(buf, val.hoverPitch());
        }
    };

    public SecurityDroneData withTerminal(BlockPos pos, String dim) {
        return new SecurityDroneData(mode, flightMode, Optional.of(pos.immutable()), Optional.of(dim),
                chargePadPos, powerCell, customName, patrolRadius, hoverAltitude,
                sonarHighlight, alertNotifications, pvpAlert, accessLock, hoverYaw, hoverPitch);
    }

    public SecurityDroneData withChargePad(GlobalPos padPos) {
        return new SecurityDroneData(mode, flightMode, terminalPos, terminalDim,
                Optional.of(padPos), powerCell, customName, patrolRadius, hoverAltitude,
                sonarHighlight, alertNotifications, pvpAlert, accessLock, hoverYaw, hoverPitch);
    }
}
