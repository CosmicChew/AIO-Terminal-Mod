package com.cosmicchew.terminalmod.radiation;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.init.ModAttachments;
import com.cosmicchew.terminalmod.init.ModEffects;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.HazmatArmorItem;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.item.WrenchItem;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.network.RadiationSyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Server-side Per-Chunk Radiation Contamination, Nuclear Poisoning & Shielding manager:
 * - Mek Suit (with Radiation Shielding Module powered): 100% shielding (clears/blocks Nuclear Poisoning)
 * - AIO Hazmat Suit: 20% per piece (100% full-set shielding; wears durability at >100 mSv/h when partial)
 * - Nuclear Poisoning I (150-399 mSv), II (400-749 mSv, 1 HP / 60t), III (750-1000 mSv, 2 HP / 20t)
 */
@EventBusSubscriber(modid = TerminalMod.MODID)
public final class RadiationHandler {
    public static final int MAX_DOSE_MSV = 1000;
    public static final ResourceKey<DamageType> RADIATION_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "radiation"));

    private RadiationHandler() {}

    public static int getPlayerDose(Player player) {
        return Math.clamp(player.getData(ModAttachments.RADIATION_DOSE.get()), 0, MAX_DOSE_MSV);
    }

    public static void setPlayerDose(Player player, int dose) {
        int clamped = Math.clamp(dose, 0, MAX_DOSE_MSV);
        player.setData(ModAttachments.RADIATION_DOSE.get(), clamped);
        if (player instanceof ServerPlayer sp && player.level() instanceof ServerLevel sl) {
            ChunkRadiationSavedData chunkData = ChunkRadiationSavedData.get(sl);
            ChunkPos cp = ChunkRadiationSavedData.fromBlockPos(sp.blockPosition());
            float cRate = chunkData.getDecayedRate(sl, cp);
            int cd = chunkData.getRemainingCooldownSeconds(sl, cp);
            int shieldPct = (int) Math.round(getShieldingFactor(sp) * 100.0);
            PacketDistributor.sendToPlayer(sp, new RadiationSyncPayload(clamped, 0, Math.round(cRate), cd, shieldPct));
        }
    }

    public static double getShieldingFactor(Player player) {
        if (AioMekArmorItem.isUpgradeEnabled(player, MekSuitUpgrade.RADIATION_SHIELDING)
                && (player.getAbilities().instabuild || AioMekArmorItem.getTotalSuitEnergy(player) > 0)) {
            return 1.0;
        }
        int hazmatPieces = 0;
        for (EquipmentSlot slot : AioMekArmorItem.ARMOR_SLOTS) {
            if (player.getItemBySlot(slot).getItem() instanceof HazmatArmorItem) {
                hazmatPieces++;
            }
        }
        if (hazmatPieces >= 4) return 1.0;
        return hazmatPieces * 0.20;
    }

    @SubscribeEvent
    public static void onBlockBreak(BreakBlockEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Player player = event.getPlayer();
        if (player != null && player.getMainHandItem().getItem() instanceof WrenchItem) return;

        BlockPos pos = event.getPos();
        BlockEntity be = level.getBlockEntity(pos);
        float spillRate = 0.0F;

        if (be instanceof NuclearReactorBlockEntity reactor) {
            if (reactor.getFuelBurnRemaining() > 0 || !reactor.getItem(NuclearReactorBlockEntity.SLOT_WASTE).isEmpty()
                    || !reactor.getItem(NuclearReactorBlockEntity.SLOT_DEPLETED).isEmpty()) {
                spillRate = 180.0F;
            }
        } else if (be instanceof FluidTankBlockEntity) {
            var fh = level.getCapability(Capabilities.Fluid.BLOCK, pos, null);
            if (fh != null && fh.size() > 0) {
                var fluid = fh.getResource(0);
                if (!fluid.isEmpty() && fluid.getFluid() == ModFluids.SOURCES.get(FluidType.URANIUM_HEXAFLUORIDE).get()) {
                    spillRate = 120.0F;
                }
            }
        } else if (be instanceof Container container && !(be instanceof TerminalBlockEntity)) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack st = container.getItem(i);
                if (st.is(ModItems.NUCLEAR_WASTE.get())) spillRate += Math.min(100.0F, st.getCount() * 15.0F);
                else if (st.is(ModItems.PLUTONIUM_PELLET.get())) spillRate += Math.min(100.0F, st.getCount() * 12.0F);
            }
        }

        if (spillRate > 0.0F) {
            float clamped = Math.clamp(spillRate, 75.0F, 250.0F);
            ChunkRadiationSavedData.get(level).addRadiation(level, pos, clamped, true);
            if (player != null) {
                player.sendSystemMessage(Component.literal(String.format(
                                "RADIATION SPILL! Un-wrenched breach released +%.0f mSv/h into nearby chunks!", clamped))
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !(player.level() instanceof ServerLevel level)) return;
        if (player.tickCount % 20 != 0) return;

        if (player.isCreative() || player.isSpectator()) {
            if (getPlayerDose(player) > 0) setPlayerDose(player, 0);
            return;
        }

        ChunkRadiationSavedData chunkData = ChunkRadiationSavedData.get(level);
        updateNearbyEnvironmentalSources(player, level, chunkData);

        ChunkPos cp = ChunkRadiationSavedData.fromBlockPos(player.blockPosition());
        float chunkRateMsvH = chunkData.getDecayedRate(level, cp);
        int cooldownSec = chunkData.getRemainingCooldownSeconds(level, cp);
        int itemAmbient = computeInventoryRadiation(player);
        int rawAmbient = itemAmbient + Math.round(chunkRateMsvH / 10.0F);

        double shield = getShieldingFactor(player);
        int shieldPct = (int) Math.round(shield * 100.0);
        int currentDose = getPlayerDose(player);
        int nextDose;

        if (shield >= 1.0) {
            player.removeEffect(ModEffects.NUCLEAR_POISONING);
            nextDose = Math.max(0, currentDose - 2);
        } else if (rawAmbient > 0) {
            int effectiveGain = Math.max(0, (int) Math.round(rawAmbient * (1.0 - shield)));
            nextDose = Math.min(MAX_DOSE_MSV, currentDose + effectiveGain);
        } else {
            nextDose = Math.max(0, currentDose - 1);
        }

        // Hazmat durability wear only during high >100 mSv/h chunk exposure
        if (chunkRateMsvH > 100.0F && shield > 0.0 && shield < 1.0) {
            for (EquipmentSlot slot : AioMekArmorItem.ARMOR_SLOTS) {
                ItemStack armor = player.getItemBySlot(slot);
                if (armor.getItem() instanceof HazmatArmorItem) {
                    armor.hurtAndBreak(1, player, slot);
                }
            }
        }

        player.setData(ModAttachments.RADIATION_DOSE.get(), nextDose);

        if (hasGeigerCounter(player) && (rawAmbient > 0 || chunkRateMsvH >= 0.1F || nextDose > 0)) {
            float pitch = 1.5F + Math.min(0.5F, (rawAmbient + chunkRateMsvH / 20.0F + nextDose / 200.0F) * 0.02F);
            level.playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.22F, pitch);
        }

        if (shield < 1.0) {
            DamageSource radDamage = level.damageSources().source(RADIATION_DAMAGE);
            if (nextDose >= 150 && nextDose <= 399) {
                player.addEffect(new MobEffectInstance(ModEffects.NUCLEAR_POISONING, 60, 0, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 60, 0, true, false));
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 60, 0, true, false));
            } else if (nextDose >= 400 && nextDose <= 749) {
                player.addEffect(new MobEffectInstance(ModEffects.NUCLEAR_POISONING, 60, 1, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false));
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, false));
                if (player.tickCount % 60 == 0) {
                    player.hurtServer(level, radDamage, 1.0F);
                }
            } else if (nextDose >= 750) {
                player.addEffect(new MobEffectInstance(ModEffects.NUCLEAR_POISONING, 60, 2, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, true, false));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1, true, false));
                player.hurtServer(level, radDamage, 2.0F);
            }
        }

        if (player instanceof ServerPlayer sp) {
            PacketDistributor.sendToPlayer(sp, new RadiationSyncPayload(
                    nextDose, rawAmbient, Math.round(chunkRateMsvH), cooldownSec, shieldPct));
        }
    }

    private static void updateNearbyEnvironmentalSources(Player player, ServerLevel level, ChunkRadiationSavedData chunkData) {
        BlockPos pPos = player.blockPosition();
        int minCx = (pPos.getX() - 16) >> 4;
        int maxCx = (pPos.getX() + 16) >> 4;
        int minCz = (pPos.getZ() - 16) >> 4;
        int maxCz = (pPos.getZ() + 16) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (var be : chunk.getBlockEntities().values()) {
                    if (be instanceof NuclearReactorBlockEntity reactor && !reactor.isMultiblockFormed()) {
                        if (reactor.getFuelBurnRemaining() > 0 || reactor.getTemperature() > 350
                                || !reactor.getItem(NuclearReactorBlockEntity.SLOT_WASTE).isEmpty()) {
                            chunkData.addRadiation(level, reactor.getBlockPos(), 10.0F, false);
                        }
                    }
                }
            }
        }

        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16.0));
        for (ItemEntity drop : drops) {
            ItemStack st = drop.getItem();
            if (st.is(ModItems.NUCLEAR_WASTE.get())
                    || st.is(ModItems.PLUTONIUM_PELLET.get())
                    || st.is(ModItems.DEPLETED_URANIUM_ROD.get())) {
                chunkData.addRadiation(level, drop.blockPosition(), 2.0F, false);
            }
        }
    }

    private static boolean hasGeigerCounter(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(ModItems.GEIGER_COUNTER.get())) {
                return true;
            }
        }
        return false;
    }

    private static int computeInventoryRadiation(Player player) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.isEmpty()) continue;
            if (st.is(ModItems.NUCLEAR_WASTE.get())) {
                total += Math.min(40, st.getCount() * 4);
            } else if (st.is(ModItems.PLUTONIUM_PELLET.get())) {
                total += Math.min(30, st.getCount() * 3);
            } else if (st.is(ModItems.DEPLETED_URANIUM_ROD.get())) {
                total += Math.min(24, st.getCount() * 2);
            }
        }
        return total;
    }
}
