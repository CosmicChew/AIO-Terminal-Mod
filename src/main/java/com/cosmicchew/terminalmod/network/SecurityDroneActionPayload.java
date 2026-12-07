package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SecurityDroneActionPayload(int entityId, int action, int value, String text) implements CustomPacketPayload {
    public static final int ACTION_CYCLE_MODE = 0;
    public static final int ACTION_SET_FLIGHT_MODE = 1;
    public static final int ACTION_SET_PATROL_RADIUS = 2;
    public static final int ACTION_SET_HOVER_ALTITUDE = 3;
    public static final int ACTION_TOGGLE_SONAR = 4;
    public static final int ACTION_TOGGLE_ALERTS = 5;
    public static final int ACTION_TOGGLE_PVP_ALERT = 6;
    public static final int ACTION_CYCLE_ACCESS_LOCK = 7;
    public static final int ACTION_RENAME = 8;
    public static final int ACTION_RECORD_SNAPSHOT = 9;
    public static final int ACTION_TOGGLE_WIREFRAME = 10;
    public static final int ACTION_TOGGLE_ALL_NEARBY_WIREFRAMES = 11;
    public static final int ACTION_TOGGLE_GHOST_PREVIEW = 12;
    public static final int ACTION_TOGGLE_STRICT_OVERWRITE = 13;

    public SecurityDroneActionPayload(int entityId, int action) {
        this(entityId, action, 0, "");
    }

    public SecurityDroneActionPayload(int entityId, int action, int value) {
        this(entityId, action, value, "");
    }

    public static final Type<SecurityDroneActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "security_drone_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SecurityDroneActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, SecurityDroneActionPayload::entityId,
                    ByteBufCodecs.VAR_INT, SecurityDroneActionPayload::action,
                    ByteBufCodecs.VAR_INT, SecurityDroneActionPayload::value,
                    ByteBufCodecs.STRING_UTF8, SecurityDroneActionPayload::text,
                    SecurityDroneActionPayload::new
            );

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SecurityDroneActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (payload.action() == ACTION_TOGGLE_ALL_NEARBY_WIREFRAMES && sp.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                var box = sp.getBoundingBox().inflate(64.0);
                var drones = sl.getEntitiesOfClass(AioSecurityDroneEntity.class, box,
                        d -> d.isAlive() && d.canAccess(sp));
                if (drones.isEmpty()) {
                    sp.sendOverlayMessage(Component.literal("No accessible Security/Repair Drones within 64m.")
                            .withStyle(net.minecraft.ChatFormatting.YELLOW));
                    return;
                }
                boolean targetState = drones.stream().noneMatch(AioSecurityDroneEntity::isShowZoneWireframe);
                for (AioSecurityDroneEntity d : drones) {
                    d.setZoneWireframe(targetState);
                }
                sp.sendOverlayMessage(Component.literal("Repair Zone Wireframe: " + (targetState ? "ON" : "OFF")
                        + " (" + drones.size() + " drone" + (drones.size() == 1 ? "" : "s") + ")")
                        .withStyle(targetState ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GRAY));
                return;
            }
            if (sp.level().getEntity(payload.entityId()) instanceof AioSecurityDroneEntity drone
                    && drone.distanceToSqr(sp) <= 64.0
                    && drone.canAccess(sp)) {
                switch (payload.action()) {
                    case ACTION_CYCLE_MODE -> drone.cycleMode();
                    case ACTION_SET_FLIGHT_MODE -> drone.setFlightMode(payload.value());
                    case ACTION_SET_PATROL_RADIUS -> drone.setPatrolRadius(
                            Math.clamp(payload.value(), 8, com.cosmicchew.terminalmod.config.ServerConfig.getMekDroneSensorRadius()));
                    case ACTION_SET_HOVER_ALTITUDE -> drone.setHoverAltitude(payload.value());
                    case ACTION_TOGGLE_SONAR -> drone.toggleSonarHighlight();
                    case ACTION_TOGGLE_ALERTS -> drone.toggleAlertNotifications();
                    case ACTION_TOGGLE_PVP_ALERT -> drone.togglePvpAlert();
                    case ACTION_CYCLE_ACCESS_LOCK -> drone.cycleAccessLock();
                    case ACTION_RENAME -> {
                        String trimmed = payload.text() == null ? "" : payload.text().trim();
                        if (trimmed.isEmpty()) {
                            drone.setCustomName(null);
                        } else {
                            drone.setCustomName(Component.literal(trimmed.substring(0, Math.min(32, trimmed.length()))));
                        }
                    }
                    case ACTION_RECORD_SNAPSHOT -> {
                        if (sp.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                            int count = drone.recordBaseSnapshot(sl);
                            sp.sendOverlayMessage(Component.literal("Recorded Base Snapshot: MONITORING " + count + " BLOCKS")
                                    .withStyle(net.minecraft.ChatFormatting.GREEN));
                        }
                    }
                    case ACTION_TOGGLE_WIREFRAME -> drone.toggleZoneWireframe();
                    case ACTION_TOGGLE_GHOST_PREVIEW -> drone.toggleGhostPreview();
                    case ACTION_TOGGLE_STRICT_OVERWRITE -> {
                        if (!com.cosmicchew.terminalmod.config.ServerConfig.isMekRepairDroneAllowStrictOverwrite()) {
                            sp.sendOverlayMessage(Component.literal("Strict Overwrite is disabled in Server Config (Restore-Only Mode).")
                                    .withStyle(net.minecraft.ChatFormatting.YELLOW));
                        } else {
                            boolean on = drone.toggleStrictOverwrite();
                            sp.sendOverlayMessage(Component.literal("Strict Overwrite: " + (on ? "ON (Non-TE Blocks)" : "OFF (Restore-Only)"))
                                    .withStyle(on ? net.minecraft.ChatFormatting.GOLD : net.minecraft.ChatFormatting.GREEN));
                        }
                    }
                }
            }
        });
    }
}
