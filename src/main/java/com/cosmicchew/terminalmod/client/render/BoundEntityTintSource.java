package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.item.MobCanisterItem;
import com.cosmicchew.terminalmod.item.MobCoreItem;
import com.cosmicchew.terminalmod.item.MobEssenceItem;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * NeoForge 26.1.2 {@link ItemTintSource} resolving layer 1 (primary) and layer 2 (secondary)
 * colors from the item's {@code BOUND_ENTITY_TYPE} component via {@link MobColorResolver}.
 */
@OnlyIn(Dist.CLIENT)
public record BoundEntityTintSource(int layer) implements ItemTintSource {
    public static final MapCodec<BoundEntityTintSource> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.INT.optionalFieldOf("layer", 1).forGetter(BoundEntityTintSource::layer)
            ).apply(instance, BoundEntityTintSource::new)
    );

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
        Identifier id = stack.get(ModDataComponents.BOUND_ENTITY_TYPE.get());
        if (id == null) {
            if (stack.getItem() instanceof MobEssenceItem) {
                id = MobEssenceItem.getBoundEntityId(stack);
            } else if (stack.getItem() instanceof MobCoreItem) {
                id = MobCoreItem.getBoundEntityId(stack);
            } else if (stack.getItem() instanceof MobCanisterItem) {
                id = MobCanisterItem.getBoundEntityId(stack);
            }
        }
        return MobColorResolver.getColor(id, layer);
    }

    @Override
    public MapCodec<? extends ItemTintSource> type() {
        return MAP_CODEC;
    }
}
