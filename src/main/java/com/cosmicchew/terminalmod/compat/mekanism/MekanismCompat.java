package com.cosmicchew.terminalmod.compat.mekanism;

import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Soft-dependency Mekanism Joules (J) charging bridge (1 FE = 2.5 J).
 * Strictly guarded by {@code ModList.get().isLoaded("mekanism")} and reflection
 * so Mekanism is never a compile-time or runtime hard dependency.
 */
public final class MekanismCompat {
    public static final String MODID = "mekanism";
    public static final double FE_TO_JOULES_RATIO = 2.5; // Standard Mekanism conversion: 1 FE = 2.5 J

    private MekanismCompat() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MODID);
    }

    /**
     * Attempts to charge a Mekanism Joules-based item using Mekanism's {@code STRICT_ENERGY}
     * item capability (1 FE = 2.5 J).
     *
     * @param stack Target item stack
     * @param maxFe Maximum FE available to transfer
     * @return Actual FE consumed (0 if item does not accept Mekanism Joules or is full)
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static int chargeMekanismItem(ItemStack stack, int maxFe) {
        if (!isLoaded() || stack.isEmpty() || maxFe <= 0) {
            return 0;
        }
        try {
            Class<?> capsClass = Class.forName("mekanism.common.capabilities.Capabilities");
            Object strictEnergyCap = capsClass.getField("STRICT_ENERGY").get(null);
            Object itemCap = strictEnergyCap.getClass().getMethod("item").invoke(strictEnergyCap);

            var getCapMethod = ItemStack.class.getMethod("getCapability", Class.forName("net.neoforged.neoforge.capabilities.ItemCapability"));
            Object handler = getCapMethod.invoke(stack, itemCap);
            if (handler == null) {
                return 0;
            }

            Class<?> actionClass = Class.forName("mekanism.api.Action");
            Object execute = Enum.valueOf((Class<Enum>) actionClass, "EXECUTE");

            long joulesToInsert = Math.max(1L, Math.round(maxFe * FE_TO_JOULES_RATIO));
            // Try Mekanism 10.6+ long-based insertEnergy(long, Action)
            try {
                var insertLong = handler.getClass().getMethod("insertEnergy", long.class, actionClass);
                Object remObj = insertLong.invoke(handler, joulesToInsert, execute);
                if (remObj instanceof Number remNum) {
                    long acceptedJ = Math.max(0L, joulesToInsert - remNum.longValue());
                    if (acceptedJ > 0L) {
                        int consumedFe = (int) Math.ceil(acceptedJ / FE_TO_JOULES_RATIO);
                        return Math.min(maxFe, Math.max(1, consumedFe));
                    }
                }
            } catch (NoSuchMethodException ignored) {
                // Fallback for FloatingLong-based Mekanism API versions
                Class<?> floatingLongClass = Class.forName("mekanism.api.math.FloatingLong");
                Object flAmount = floatingLongClass.getMethod("create", double.class).invoke(null, maxFe * FE_TO_JOULES_RATIO);
                var insertFl = handler.getClass().getMethod("insertEnergy", floatingLongClass, actionClass);
                Object remObj = insertFl.invoke(handler, flAmount, execute);
                if (remObj != null) {
                    double remVal = ((Number) floatingLongClass.getMethod("doubleValue").invoke(remObj)).doubleValue();
                    double acceptedJ = Math.max(0.0, (maxFe * FE_TO_JOULES_RATIO) - remVal);
                    if (acceptedJ > 1e-6) {
                        int consumedFe = (int) Math.ceil(acceptedJ / FE_TO_JOULES_RATIO);
                        return Math.min(maxFe, Math.max(1, consumedFe));
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }
}
