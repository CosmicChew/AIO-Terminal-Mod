package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves cached primary & secondary ARGB tint colors for any bound {@link EntityType},
 * checking {@link MobGrindType}, {@link SpawnEggItem}, and deterministic {@link Identifier} HSV hashing.
 */
@OnlyIn(Dist.CLIENT)
public final class MobColorResolver {
    private static final Map<Identifier, int[]> COLOR_CACHE = new ConcurrentHashMap<>();
    private static final int[] DEFAULT_COLORS = new int[]{0xFF9B59B6, 0xFF00E5FF};

    private MobColorResolver() {}

    public static int getColor(@Nullable Identifier entityId, int layer) {
        if (entityId == null) {
            return layer == 2 ? DEFAULT_COLORS[1] : DEFAULT_COLORS[0];
        }
        int[] pair = COLOR_CACHE.computeIfAbsent(entityId, MobColorResolver::resolveColors);
        return layer == 2 ? pair[1] : pair[0];
    }

    private static int[] resolveColors(Identifier entityId) {
        EntityType<?> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId).orElse(null);
        if (entityType != null) {
            MobGrindType legacy = MobGrindType.fromEntityType(entityType);
            if (legacy != null) {
                return new int[]{
                        ARGB.opaque(legacy.getPrimaryColor()),
                        ARGB.opaque(legacy.getSecondaryColor())
                };
            }

            // Soft reflection check for third-party modded SpawnEggItem subclasses exposing getColor(int)
            var eggOpt = SpawnEggItem.byId(entityType);
            if (eggOpt.isPresent()) {
                Object eggItem = eggOpt.get().value();
                try {
                    Method getColor = eggItem.getClass().getMethod("getColor", int.class);
                    int c0 = (int) getColor.invoke(eggItem, 0);
                    int c1 = (int) getColor.invoke(eggItem, 1);
                    if ((c0 & 0x00FFFFFF) != 0 || (c1 & 0x00FFFFFF) != 0) {
                        return new int[]{ARGB.opaque(c0), ARGB.opaque(c1)};
                    }
                } catch (Throwable ignored) {}
            }
        }

        // Deterministic vibrant HSV fallback from entityId hash
        int hash = entityId.toString().hashCode();
        float hue = ((hash & 0xFFFF) / 65535.0F);
        int primary = ARGB.opaque(Mth.hsvToRgb(hue, 0.72F, 0.92F));
        int secondary = ARGB.opaque(Mth.hsvToRgb((hue + 0.14F) % 1.0F, 0.65F, 0.78F));
        return new int[]{primary, secondary};
    }
}
