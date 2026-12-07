package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent DataComponent stored on {@link MindChipItem} stacks:
 * - {@code chipTier}: 1 (MK-I), 2 (MK-II), 3 (MK-III)
 * - {@code knowledge}: 0 to 50 (trained via Scanner Gun)
 * - Role-specific AI rule filters and universal power conservation settings.
 */
public record MindChipData(
        int chipTier,
        int knowledge,
        // Combat & Sentry target filters
        boolean targetHostileMobs,
        boolean creeperSafeDistance,
        boolean targetEndermen,
        boolean pvpGuard,
        int targetPriority, // 0 = Closest, 1 = Lowest HP, 2 = Attacking Owner First
        boolean allowAioSwordSpecial,
        // Miner filters
        boolean oreTagFilter,
        boolean skipVanillaStone,
        List<String> blockFilterIds,
        // Logistics restock thresholds
        int minFoodThreshold,
        int minAmmoThreshold,
        int minTorchThreshold,
        List<String> customRestockIds,
        // Medic triage settings
        int medicHpPercent,
        boolean medicSelfOnly,
        // Power conservation rules (all chips)
        int returnToChargePercent,
        boolean idleSleepMode
) {
    public static final int MIN_TIER = 1;
    public static final int MAX_TIER = 3;
    public static final int MAX_KNOWLEDGE = 50;
    public static final int PRIORITY_CLOSEST = 0;
    public static final int PRIORITY_LOWEST_HP = 1;
    public static final int PRIORITY_OWNER_THREAT = 2;

    public static final MindChipData DEFAULT = new MindChipData(
            1, 0,
            true, true, false, false, PRIORITY_OWNER_THREAT, true,
            true, true, List.of(),
            16, 16, 16, List.of(),
            50, false,
            15, false
    );

    public MindChipData {
        chipTier = Math.clamp(chipTier, MIN_TIER, MAX_TIER);
        knowledge = Math.clamp(knowledge, 0, MAX_KNOWLEDGE);
        targetPriority = Math.clamp(targetPriority, 0, 2);
        minFoodThreshold = Math.clamp(minFoodThreshold, 4, 64);
        minAmmoThreshold = Math.clamp(minAmmoThreshold, 4, 64);
        minTorchThreshold = Math.clamp(minTorchThreshold, 4, 64);
        medicHpPercent = Math.clamp(medicHpPercent, 25, 75);
        returnToChargePercent = Math.clamp(returnToChargePercent, 10, 40);
        blockFilterIds = blockFilterIds != null ? List.copyOf(blockFilterIds.subList(0, Math.min(4, blockFilterIds.size()))) : List.of();
        customRestockIds = customRestockIds != null ? List.copyOf(customRestockIds.subList(0, Math.min(4, customRestockIds.size()))) : List.of();
    }

    public static final Codec<MindChipData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("chip_tier", 1).forGetter(MindChipData::chipTier),
            Codec.INT.optionalFieldOf("knowledge", 0).forGetter(MindChipData::knowledge),
            Codec.BOOL.optionalFieldOf("target_hostile_mobs", true).forGetter(MindChipData::targetHostileMobs),
            Codec.BOOL.optionalFieldOf("creeper_safe_distance", true).forGetter(MindChipData::creeperSafeDistance),
            Codec.BOOL.optionalFieldOf("target_endermen", false).forGetter(MindChipData::targetEndermen),
            Codec.BOOL.optionalFieldOf("pvp_guard", false).forGetter(MindChipData::pvpGuard),
            Codec.INT.optionalFieldOf("target_priority", PRIORITY_OWNER_THREAT).forGetter(MindChipData::targetPriority),
            Codec.INT.optionalFieldOf("miner_flags", 7).forGetter(d ->
                    (d.oreTagFilter() ? 1 : 0) | (d.skipVanillaStone() ? 2 : 0) | (d.allowAioSwordSpecial() ? 4 : 0)),
            Codec.STRING.listOf().optionalFieldOf("block_filter_ids", List.of()).forGetter(MindChipData::blockFilterIds),
            Codec.INT.optionalFieldOf("min_food_threshold", 16).forGetter(MindChipData::minFoodThreshold),
            Codec.INT.optionalFieldOf("min_ammo_threshold", 16).forGetter(MindChipData::minAmmoThreshold),
            Codec.INT.optionalFieldOf("min_torch_threshold", 16).forGetter(MindChipData::minTorchThreshold),
            Codec.STRING.listOf().optionalFieldOf("custom_restock_ids", List.of()).forGetter(MindChipData::customRestockIds),
            Codec.INT.optionalFieldOf("medic_hp_percent", 50).forGetter(MindChipData::medicHpPercent),
            Codec.BOOL.optionalFieldOf("medic_self_only", false).forGetter(MindChipData::medicSelfOnly),
            Codec.INT.optionalFieldOf("return_to_charge_percent", 15).forGetter(d -> d.idleSleepMode() ? -d.returnToChargePercent() : d.returnToChargePercent())
    ).apply(instance, (tier, know, hostile, creeperSafe, endermen, pvp, prio, minerFlags, blocks,
                       food, ammo, torch, restock, medicHp, selfOnly, chargeAndSleep) -> {
        boolean oreTag = (minerFlags & 1) != 0;
        boolean skipStone = (minerFlags & 2) != 0;
        boolean swordSpecial = (minerFlags & 4) != 0;
        boolean sleep = chargeAndSleep < 0;
        int chargePct = Math.abs(chargeAndSleep);
        return new MindChipData(tier, know, hostile, creeperSafe, endermen, pvp, prio, swordSpecial,
                oreTag, skipStone, blocks, food, ammo, torch, restock, medicHp, selfOnly, chargePct, sleep);
    }));

    public static final StreamCodec<RegistryFriendlyByteBuf, MindChipData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MindChipData decode(RegistryFriendlyByteBuf buf) {
            int tier = ByteBufCodecs.VAR_INT.decode(buf);
            int know = ByteBufCodecs.VAR_INT.decode(buf);
            boolean hostile = ByteBufCodecs.BOOL.decode(buf);
            boolean creeperSafe = ByteBufCodecs.BOOL.decode(buf);
            boolean endermen = ByteBufCodecs.BOOL.decode(buf);
            boolean pvp = ByteBufCodecs.BOOL.decode(buf);
            int priority = ByteBufCodecs.VAR_INT.decode(buf);
            boolean swordSpecial = ByteBufCodecs.BOOL.decode(buf);
            boolean oreTag = ByteBufCodecs.BOOL.decode(buf);
            boolean skipStone = ByteBufCodecs.BOOL.decode(buf);
            int blockCount = Math.min(4, Math.max(0, ByteBufCodecs.VAR_INT.decode(buf)));
            List<String> blocks = new ArrayList<>(blockCount);
            for (int i = 0; i < blockCount; i++) blocks.add(ByteBufCodecs.STRING_UTF8.decode(buf));
            int food = ByteBufCodecs.VAR_INT.decode(buf);
            int ammo = ByteBufCodecs.VAR_INT.decode(buf);
            int torch = ByteBufCodecs.VAR_INT.decode(buf);
            int restockCount = Math.min(4, Math.max(0, ByteBufCodecs.VAR_INT.decode(buf)));
            List<String> restock = new ArrayList<>(restockCount);
            for (int i = 0; i < restockCount; i++) restock.add(ByteBufCodecs.STRING_UTF8.decode(buf));
            int medicHp = ByteBufCodecs.VAR_INT.decode(buf);
            boolean selfOnly = ByteBufCodecs.BOOL.decode(buf);
            int chargePct = ByteBufCodecs.VAR_INT.decode(buf);
            boolean sleep = ByteBufCodecs.BOOL.decode(buf);
            return new MindChipData(tier, know, hostile, creeperSafe, endermen, pvp, priority, swordSpecial,
                    oreTag, skipStone, blocks, food, ammo, torch, restock, medicHp, selfOnly, chargePct, sleep);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, MindChipData val) {
            ByteBufCodecs.VAR_INT.encode(buf, val.chipTier());
            ByteBufCodecs.VAR_INT.encode(buf, val.knowledge());
            ByteBufCodecs.BOOL.encode(buf, val.targetHostileMobs());
            ByteBufCodecs.BOOL.encode(buf, val.creeperSafeDistance());
            ByteBufCodecs.BOOL.encode(buf, val.targetEndermen());
            ByteBufCodecs.BOOL.encode(buf, val.pvpGuard());
            ByteBufCodecs.VAR_INT.encode(buf, val.targetPriority());
            ByteBufCodecs.BOOL.encode(buf, val.allowAioSwordSpecial());
            ByteBufCodecs.BOOL.encode(buf, val.oreTagFilter());
            ByteBufCodecs.BOOL.encode(buf, val.skipVanillaStone());
            int bCount = Math.min(4, val.blockFilterIds().size());
            ByteBufCodecs.VAR_INT.encode(buf, bCount);
            for (int i = 0; i < bCount; i++) ByteBufCodecs.STRING_UTF8.encode(buf, val.blockFilterIds().get(i));
            ByteBufCodecs.VAR_INT.encode(buf, val.minFoodThreshold());
            ByteBufCodecs.VAR_INT.encode(buf, val.minAmmoThreshold());
            ByteBufCodecs.VAR_INT.encode(buf, val.minTorchThreshold());
            int rCount = Math.min(4, val.customRestockIds().size());
            ByteBufCodecs.VAR_INT.encode(buf, rCount);
            for (int i = 0; i < rCount; i++) ByteBufCodecs.STRING_UTF8.encode(buf, val.customRestockIds().get(i));
            ByteBufCodecs.VAR_INT.encode(buf, val.medicHpPercent());
            ByteBufCodecs.BOOL.encode(buf, val.medicSelfOnly());
            ByteBufCodecs.VAR_INT.encode(buf, val.returnToChargePercent());
            ByteBufCodecs.BOOL.encode(buf, val.idleSleepMode());
        }
    };

    public String getTierRoman() {
        return switch (chipTier) {
            case 2 -> "MK-II";
            case 3 -> "MK-III";
            default -> "MK-I";
        };
    }

    public MindChipData withTier(int newTier) {
        return new MindChipData(newTier, knowledge, targetHostileMobs, creeperSafeDistance, targetEndermen, pvpGuard, targetPriority, allowAioSwordSpecial,
                oreTagFilter, skipVanillaStone, blockFilterIds, minFoodThreshold, minAmmoThreshold, minTorchThreshold,
                customRestockIds, medicHpPercent, medicSelfOnly, returnToChargePercent, idleSleepMode);
    }

    public MindChipData withKnowledge(int newKnowledge) {
        return new MindChipData(chipTier, newKnowledge, targetHostileMobs, creeperSafeDistance, targetEndermen, pvpGuard, targetPriority, allowAioSwordSpecial,
                oreTagFilter, skipVanillaStone, blockFilterIds, minFoodThreshold, minAmmoThreshold, minTorchThreshold,
                customRestockIds, medicHpPercent, medicSelfOnly, returnToChargePercent, idleSleepMode);
    }

    public MindChipData withCombatFilters(boolean hostile, boolean creeperSafe, boolean endermen, boolean pvp, int priority) {
        return new MindChipData(chipTier, knowledge, hostile, creeperSafe, endermen, pvp, priority, allowAioSwordSpecial,
                oreTagFilter, skipVanillaStone, blockFilterIds, minFoodThreshold, minAmmoThreshold, minTorchThreshold,
                customRestockIds, medicHpPercent, medicSelfOnly, returnToChargePercent, idleSleepMode);
    }

    public MindChipData withSwordSpecial(boolean allowed) {
        return new MindChipData(chipTier, knowledge, targetHostileMobs, creeperSafeDistance, targetEndermen, pvpGuard, targetPriority, allowed,
                oreTagFilter, skipVanillaStone, blockFilterIds, minFoodThreshold, minAmmoThreshold, minTorchThreshold,
                customRestockIds, medicHpPercent, medicSelfOnly, returnToChargePercent, idleSleepMode);
    }

    public MindChipData withMinerFilters(boolean oreTag, boolean skipStone, List<String> blocks) {
        return new MindChipData(chipTier, knowledge, targetHostileMobs, creeperSafeDistance, targetEndermen, pvpGuard, targetPriority, allowAioSwordSpecial,
                oreTag, skipStone, blocks, minFoodThreshold, minAmmoThreshold, minTorchThreshold,
                customRestockIds, medicHpPercent, medicSelfOnly, returnToChargePercent, idleSleepMode);
    }

    public MindChipData withLogisticsFilters(int food, int ammo, int torch, List<String> customIds) {
        return new MindChipData(chipTier, knowledge, targetHostileMobs, creeperSafeDistance, targetEndermen, pvpGuard, targetPriority, allowAioSwordSpecial,
                oreTagFilter, skipVanillaStone, blockFilterIds, food, ammo, torch, customIds,
                medicHpPercent, medicSelfOnly, returnToChargePercent, idleSleepMode);
    }

    public MindChipData withMedicFilters(int hpPct, boolean selfOnly) {
        return new MindChipData(chipTier, knowledge, targetHostileMobs, creeperSafeDistance, targetEndermen, pvpGuard, targetPriority, allowAioSwordSpecial,
                oreTagFilter, skipVanillaStone, blockFilterIds, minFoodThreshold, minAmmoThreshold, minTorchThreshold,
                customRestockIds, hpPct, selfOnly, returnToChargePercent, idleSleepMode);
    }

    public MindChipData withPowerRules(int chargePct, boolean sleepMode) {
        return new MindChipData(chipTier, knowledge, targetHostileMobs, creeperSafeDistance, targetEndermen, pvpGuard, targetPriority, allowAioSwordSpecial,
                oreTagFilter, skipVanillaStone, blockFilterIds, minFoodThreshold, minAmmoThreshold, minTorchThreshold,
                customRestockIds, medicHpPercent, medicSelfOnly, chargePct, sleepMode);
    }
}
