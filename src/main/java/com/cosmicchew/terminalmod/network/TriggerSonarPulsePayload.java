package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.config.CommonConfig;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.item.SonarPulseMode;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * C2S payload triggered by the Sonar Pulse keybind (default: V).
 * Validates suit installation, active mode, cooldown, and FE buffer, plays the sci-fi
 * ping sound, applies Mob glowing / Player soft-alert, scans #c:ores, and sends
 * {@link SonarPulseResultPayload} back to the caster only.
 */
public record TriggerSonarPulsePayload() implements CustomPacketPayload {
    public static final Type<TriggerSonarPulsePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "trigger_sonar_pulse"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerSonarPulsePayload> STREAM_CODEC =
            StreamCodec.unit(new TriggerSonarPulsePayload());

    public static final TagKey<Block> C_ORES_TAG =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));

    private static final int MAX_REPORTED_ORES = 2048;
    private static final Map<UUID, Long> LAST_PULSE_TICK = new ConcurrentHashMap<>();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void clearCooldowns() {
        LAST_PULSE_TICK.clear();
    }

    public static void handle(TriggerSonarPulsePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.level() instanceof ServerLevel level)) return;

            if (!AioMekArmorItem.isUpgradeInstalled(player, MekSuitUpgrade.SONAR_PULSE)) {
                return;
            }

            SonarPulseMode mode = AioMekArmorItem.getSonarPulseMode(player);
            if (mode == SonarPulseMode.OFF) {
                player.sendOverlayMessage(Component.literal("Sonar Pulse is OFF. Select a scan mode in the Mek Suit Terminal.")
                        .withStyle(ChatFormatting.YELLOW));
                return;
            }

            // 1. Cooldown check
            long now = level.getGameTime();
            int cooldownTicks = CommonConfig.getSonarPulseCooldownTicks();
            boolean creative = player.getAbilities().instabuild;
            if (!creative && cooldownTicks > 0) {
                Long lastTick = LAST_PULSE_TICK.get(player.getUUID());
                if (lastTick != null && now >= lastTick) {
                    long elapsed = now - lastTick;
                    if (elapsed < cooldownTicks) {
                        double remSec = (cooldownTicks - elapsed) / 20.0;
                        player.sendOverlayMessage(Component.literal(
                                        String.format(Locale.US, "Sonar Pulse recharging (%.1fs remaining)", remSec))
                                .withStyle(ChatFormatting.GOLD));
                        return;
                    }
                }
            }

            // 2. Energy cost check & deduction
            int feCost = CommonConfig.getSonarPulseFeCost();
            if (!creative && feCost > 0) {
                if (AioMekArmorItem.getTotalSuitEnergy(player) < feCost) {
                    player.sendOverlayMessage(Component.literal(
                                    String.format(Locale.US, "Insufficient suit power for Sonar Pulse (%,d FE required).", feCost))
                            .withStyle(ChatFormatting.RED));
                    return;
                }
                AioMekArmorItem.consumeSuitEnergy(player, feCost);
            }

            LAST_PULSE_TICK.put(player.getUUID(), now);

            // 3. Sci-fi sonar ping sound
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.35F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.55F, 1.65F);

            int radius = CommonConfig.getSonarPulseScanRadius();
            int durationTicks = CommonConfig.getSonarPulseDurationTicks();
            double radiusSq = (double) radius * (double) radius;

            int mobCount = 0;
            List<BlockPos> orePositions = new ArrayList<>();
            List<SonarPulseResultPayload.PulsedPlayerTarget> playerTargets = new ArrayList<>();

            // 4. Mobs Scan (MOBS or ALL): apply ambient Glowing without particles
            if (mode.scansMobs()) {
                AABB searchBox = player.getBoundingBox().inflate(radius);
                List<LivingEntity> entities = level.getEntitiesOfClass(
                        LivingEntity.class,
                        searchBox,
                        e -> !(e instanceof Player) && e.isAlive() && e.distanceToSqr(player) <= radiusSq
                );
                for (LivingEntity mob : entities) {
                    mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, durationTicks, 0, true, false, false));
                    mobCount++;
                }
            }

            // 5. Ores Scan (ORES or ALL): detect #c:ores within spherical radius
            if (mode.scansOres()) {
                BlockPos center = player.blockPosition();
                int cx = center.getX();
                int cy = center.getY();
                int cz = center.getZ();
                int minY = Math.max(level.getMinY(), cy - radius);
                int maxY = Math.min(level.getMaxY() - 1, cy + radius);
                BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

                for (int dx = -radius; dx <= radius; dx++) {
                    int dx2 = dx * dx;
                    for (int dz = -radius; dz <= radius; dz++) {
                        int dHoriz2 = dx2 + dz * dz;
                        if (dHoriz2 > radius * radius) continue;
                        int maxDy = (int) Math.floor(Math.sqrt(radius * radius - dHoriz2));
                        int y0 = Math.max(minY, cy - maxDy);
                        int y1 = Math.min(maxY, cy + maxDy);
                        int bx = cx + dx;
                        int bz = cz + dz;
                        for (int by = y0; by <= y1; by++) {
                            cursor.set(bx, by, bz);
                            if (!level.isLoaded(cursor)) continue;
                            if (level.getBlockState(cursor).is(C_ORES_TAG)) {
                                orePositions.add(cursor.immutable());
                            }
                        }
                    }
                }

                if (orePositions.size() > MAX_REPORTED_ORES) {
                    orePositions.sort(Comparator.comparingDouble(p -> p.distSqr(center)));
                    orePositions = new ArrayList<>(orePositions.subList(0, MAX_REPORTED_ORES));
                }
            }

            // 6. Players Scan (PLAYERS or ALL): NO Glowing effect; send soft alert to targets + caster-only highlight
            if (mode.scansPlayers()) {
                for (ServerPlayer other : level.players()) {
                    if (other == player || other.isSpectator() || !other.isAlive()) continue;
                    if (other.distanceToSqr(player) <= radiusSq) {
                        other.sendOverlayMessage(
                                Component.literal("You are not safe! ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                                        .append(Component.literal("A player has Pulsed your location!").withStyle(ChatFormatting.GOLD))
                        );
                        playerTargets.add(new SonarPulseResultPayload.PulsedPlayerTarget(
                                other.getId(), other.getX(), other.getY(), other.getZ()
                        ));
                    }
                }
            }

            // 7. Send S2C ripple + highlights strictly to the caster
            PacketDistributor.sendToPlayer(player, new SonarPulseResultPayload(
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    (float) radius,
                    durationTicks,
                    orePositions,
                    playerTargets
            ));

            // Caster summary action-bar feedback
            StringBuilder summary = new StringBuilder("Sonar Pulse [").append(mode.getDisplayName()).append("]: ");
            List<String> parts = new ArrayList<>();
            if (mode.scansMobs()) parts.add(mobCount + (mobCount == 1 ? " Mob" : " Mobs"));
            if (mode.scansOres()) parts.add(orePositions.size() + (orePositions.size() == 1 ? " Ore" : " Ores"));
            if (mode.scansPlayers()) parts.add(playerTargets.size() + (playerTargets.size() == 1 ? " Player" : " Players"));
            summary.append(String.join(", ", parts)).append(" detected");
            player.sendOverlayMessage(Component.literal(summary.toString()).withStyle(ChatFormatting.AQUA));
        });
    }
}
