package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * S2C payload delivering authoritative living-entity telemetry (health, armor, potion effects,
 * breeding/growth age, and player hunger) to the AIO Mek Helmet Telemetry Visor.
 */
public record TelemetryEntitySyncPayload(
        int entityId,
        String entityName,
        boolean isPlayer,
        boolean isAgeable,
        float health,
        float maxHealth,
        int armorValue,
        float armorToughness,
        int foodLevel,
        int ageTicks,
        boolean inLove,
        boolean hasNegativeEffect,
        List<EffectEntry> effects
) implements CustomPacketPayload {

    public record EffectEntry(
            String name,
            int amplifier,
            int durationTicks,
            boolean infinite,
            boolean beneficial
    ) {}

    public static Consumer<TelemetryEntitySyncPayload> clientHandler = payload -> {};

    public static final Type<TelemetryEntitySyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "telemetry_entity_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TelemetryEntitySyncPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public TelemetryEntitySyncPayload decode(RegistryFriendlyByteBuf buf) {
                    int entityId = buf.readVarInt();
                    String entityName = buf.readUtf(128);
                    boolean isPlayer = buf.readBoolean();
                    boolean isAgeable = buf.readBoolean();
                    float health = buf.readFloat();
                    float maxHealth = buf.readFloat();
                    int armorValue = buf.readVarInt();
                    float armorToughness = buf.readFloat();
                    int foodLevel = buf.readVarInt();
                    int ageTicks = buf.readVarInt();
                    boolean inLove = buf.readBoolean();
                    boolean hasNegative = buf.readBoolean();
                    int count = Math.min(buf.readVarInt(), 64);
                    List<EffectEntry> effects = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        effects.add(new EffectEntry(
                                buf.readUtf(64),
                                buf.readVarInt(),
                                buf.readVarInt(),
                                buf.readBoolean(),
                                buf.readBoolean()
                        ));
                    }
                    return new TelemetryEntitySyncPayload(
                            entityId, entityName, isPlayer, isAgeable,
                            health, maxHealth, armorValue, armorToughness,
                            foodLevel, ageTicks, inLove, hasNegative, effects
                    );
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, TelemetryEntitySyncPayload value) {
                    buf.writeVarInt(value.entityId());
                    buf.writeUtf(value.entityName(), 128);
                    buf.writeBoolean(value.isPlayer());
                    buf.writeBoolean(value.isAgeable());
                    buf.writeFloat(value.health());
                    buf.writeFloat(value.maxHealth());
                    buf.writeVarInt(value.armorValue());
                    buf.writeFloat(value.armorToughness());
                    buf.writeVarInt(value.foodLevel());
                    buf.writeVarInt(value.ageTicks());
                    buf.writeBoolean(value.inLove());
                    buf.writeBoolean(value.hasNegativeEffect());
                    int count = Math.min(value.effects().size(), 64);
                    buf.writeVarInt(count);
                    for (int i = 0; i < count; i++) {
                        EffectEntry e = value.effects().get(i);
                        buf.writeUtf(e.name(), 64);
                        buf.writeVarInt(e.amplifier());
                        buf.writeVarInt(e.durationTicks());
                        buf.writeBoolean(e.infinite());
                        buf.writeBoolean(e.beneficial());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TelemetryEntitySyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
