package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * C2S request sent by the AIO Mek Helmet Telemetry Visor when aiming at a living entity
 * (passive mob or another player) to fetch authoritative server-side health, armor,
 * potion effects, breeding/growth age, and player hunger data.
 */
public record TelemetryEntityRequestPayload(int entityId) implements CustomPacketPayload {

    public static final Type<TelemetryEntityRequestPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "telemetry_entity_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TelemetryEntityRequestPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public TelemetryEntityRequestPayload decode(RegistryFriendlyByteBuf buf) {
                    return new TelemetryEntityRequestPayload(buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, TelemetryEntityRequestPayload value) {
                    buf.writeVarInt(value.entityId());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TelemetryEntityRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (!AioMekArmorItem.isUpgradeEnabledInSlot(sp, EquipmentSlot.HEAD, MekSuitUpgrade.TELEMETRY_VISOR)) {
                return;
            }
            if (!sp.getAbilities().instabuild && AioMekArmorItem.getTotalSuitEnergy(sp) <= 0) {
                return;
            }
            Entity target = sp.level().getEntity(payload.entityId());
            if (!(target instanceof LivingEntity living) || !living.isAlive()) return;
            if (sp.distanceToSqr(living) > 36.0 * 36.0) return;

            boolean isPlayer = living instanceof Player;
            boolean isAgeable = living instanceof AgeableMob;
            float health = living.getHealth();
            float maxHealth = living.getMaxHealth();
            int armorValue = living.getArmorValue();
            float armorToughness = (float) living.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            int foodLevel = (living instanceof Player p) ? p.getFoodData().getFoodLevel() : -1;
            int ageTicks = (living instanceof AgeableMob ageable) ? ageable.getAge() : 0;
            boolean inLove = (living instanceof Animal animal) && animal.isInLove();

            List<TelemetryEntitySyncPayload.EffectEntry> effects = new ArrayList<>();
            boolean hasNegativeEffect = false;
            for (MobEffectInstance inst : living.getActiveEffects()) {
                boolean beneficial = inst.getEffect().value().isBeneficial();
                if (!beneficial) {
                    hasNegativeEffect = true;
                }
                effects.add(new TelemetryEntitySyncPayload.EffectEntry(
                        inst.getEffect().value().getDisplayName().getString(),
                        inst.getAmplifier(),
                        inst.getDuration(),
                        inst.isInfiniteDuration(),
                        beneficial
                ));
            }

            PacketDistributor.sendToPlayer(sp, new TelemetryEntitySyncPayload(
                    living.getId(),
                    living.getDisplayName().getString(),
                    isPlayer,
                    isAgeable,
                    health,
                    maxHealth,
                    armorValue,
                    armorToughness,
                    foodLevel,
                    ageTicks,
                    inLove,
                    hasNegativeEffect,
                    effects
            ));
        });
    }
}
