package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * Immutable DataComponent payload stored on {@link AioMekSwordItem} stacks tracking
 * the installed level of each {@link SwordEnchantModule}.
 */
public record MekSwordModuleData(
        int sharpness,
        int smite,
        int baneOfArthropods,
        int knockback,
        int fireAspect,
        int looting,
        int sweepingEdge
) {
    public static final MekSwordModuleData EMPTY = new MekSwordModuleData(0, 0, 0, 0, 0, 0, 0);

    public static final Codec<MekSwordModuleData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("sharpness", 0).forGetter(MekSwordModuleData::sharpness),
            Codec.INT.optionalFieldOf("smite", 0).forGetter(MekSwordModuleData::smite),
            Codec.INT.optionalFieldOf("bane_of_arthropods", 0).forGetter(MekSwordModuleData::baneOfArthropods),
            Codec.INT.optionalFieldOf("knockback", 0).forGetter(MekSwordModuleData::knockback),
            Codec.INT.optionalFieldOf("fire_aspect", 0).forGetter(MekSwordModuleData::fireAspect),
            Codec.INT.optionalFieldOf("looting", 0).forGetter(MekSwordModuleData::looting),
            Codec.INT.optionalFieldOf("sweeping_edge", 0).forGetter(MekSwordModuleData::sweepingEdge)
    ).apply(instance, MekSwordModuleData::new));

    public static final StreamCodec<ByteBuf, MekSwordModuleData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MekSwordModuleData::sharpness,
            ByteBufCodecs.VAR_INT, MekSwordModuleData::smite,
            ByteBufCodecs.VAR_INT, MekSwordModuleData::baneOfArthropods,
            ByteBufCodecs.VAR_INT, MekSwordModuleData::knockback,
            ByteBufCodecs.VAR_INT, MekSwordModuleData::fireAspect,
            ByteBufCodecs.VAR_INT, MekSwordModuleData::looting,
            ByteBufCodecs.VAR_INT, MekSwordModuleData::sweepingEdge,
            MekSwordModuleData::new
    );

    public MekSwordModuleData {
        sharpness = Mth.clamp(sharpness, 0, SwordEnchantModule.SHARPNESS.getMaxLevel());
        smite = Mth.clamp(smite, 0, SwordEnchantModule.SMITE.getMaxLevel());
        baneOfArthropods = Mth.clamp(baneOfArthropods, 0, SwordEnchantModule.BANE_OF_ARTHROPODS.getMaxLevel());
        knockback = Mth.clamp(knockback, 0, SwordEnchantModule.KNOCKBACK.getMaxLevel());
        fireAspect = Mth.clamp(fireAspect, 0, SwordEnchantModule.FIRE_ASPECT.getMaxLevel());
        looting = Mth.clamp(looting, 0, SwordEnchantModule.LOOTING.getMaxLevel());
        sweepingEdge = Mth.clamp(sweepingEdge, 0, SwordEnchantModule.SWEEPING_EDGE.getMaxLevel());

        // Enforce vanilla mutual exclusion across Sharpness / Smite / Bane of Arthropods
        if (sharpness > 0) {
            smite = 0;
            baneOfArthropods = 0;
        } else if (smite > 0) {
            baneOfArthropods = 0;
        }
    }

    public int getLevel(SwordEnchantModule module) {
        return switch (module) {
            case SHARPNESS -> sharpness;
            case SMITE -> smite;
            case BANE_OF_ARTHROPODS -> baneOfArthropods;
            case KNOCKBACK -> knockback;
            case FIRE_ASPECT -> fireAspect;
            case LOOTING -> looting;
            case SWEEPING_EDGE -> sweepingEdge;
        };
    }

    public boolean canInstall(SwordEnchantModule module) {
        if (!module.isDamageGroup()) {
            return true;
        }
        for (SwordEnchantModule other : SwordEnchantModule.ALL) {
            if (module.conflictsWith(other) && getLevel(other) > 0) {
                return false;
            }
        }
        return true;
    }

    public MekSwordModuleData withLevel(SwordEnchantModule module, int level) {
        int clamped = Mth.clamp(level, 0, module.getMaxLevel());
        return switch (module) {
            case SHARPNESS -> new MekSwordModuleData(clamped, clamped > 0 ? 0 : smite, clamped > 0 ? 0 : baneOfArthropods, knockback, fireAspect, looting, sweepingEdge);
            case SMITE -> new MekSwordModuleData(clamped > 0 ? 0 : sharpness, clamped, clamped > 0 ? 0 : baneOfArthropods, knockback, fireAspect, looting, sweepingEdge);
            case BANE_OF_ARTHROPODS -> new MekSwordModuleData(clamped > 0 ? 0 : sharpness, clamped > 0 ? 0 : smite, clamped, knockback, fireAspect, looting, sweepingEdge);
            case KNOCKBACK -> new MekSwordModuleData(sharpness, smite, baneOfArthropods, clamped, fireAspect, looting, sweepingEdge);
            case FIRE_ASPECT -> new MekSwordModuleData(sharpness, smite, baneOfArthropods, knockback, clamped, looting, sweepingEdge);
            case LOOTING -> new MekSwordModuleData(sharpness, smite, baneOfArthropods, knockback, fireAspect, clamped, sweepingEdge);
            case SWEEPING_EDGE -> new MekSwordModuleData(sharpness, smite, baneOfArthropods, knockback, fireAspect, looting, clamped);
        };
    }

    public int installedCount() {
        int count = 0;
        for (SwordEnchantModule mod : SwordEnchantModule.ALL) {
            if (getLevel(mod) > 0) count++;
        }
        return count;
    }

    public boolean isEmpty() {
        return installedCount() == 0;
    }
}
