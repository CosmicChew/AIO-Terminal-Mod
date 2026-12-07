package com.cosmicchew.terminalmod.compat.mekanism;

import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.ItemCapability;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Soft-dependency Mekanism Joules (J) charging bridge (1 FE = 2.5 J).
 * Strictly guarded by {@code ModList.get().isLoaded("mekanism")} and cached reflection
 * so Mekanism is never a compile-time or runtime hard dependency.
 */
public final class MekanismCompat {
    public static final String MODID = "mekanism";
    public static final double FE_TO_JOULES_RATIO = 2.5; // Standard Mekanism conversion: 1 FE = 2.5 J

    private static volatile boolean bridgeResolved = false;
    @Nullable
    private static Object strictEnergyItemCap;
    @Nullable
    private static Method getCapabilityMethod;
    @Nullable
    private static Class<?> actionClass;
    @Nullable
    private static Object executeAction;
    @Nullable
    private static Class<?> floatingLongClass;
    @Nullable
    private static Method floatingLongCreateMethod;
    @Nullable
    private static Method floatingLongDoubleValueMethod;

    private MekanismCompat() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MODID);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void ensureBridgeResolved() {
        if (bridgeResolved) return;
        synchronized (MekanismCompat.class) {
            if (bridgeResolved) return;
            try {
                Class<?> capsClass = Class.forName("mekanism.common.capabilities.Capabilities");
                Object strictEnergyCap = capsClass.getField("STRICT_ENERGY").get(null);
                Object itemCap = strictEnergyCap.getClass().getMethod("item").invoke(strictEnergyCap);
                Method getCap = ItemStack.class.getMethod("getCapability", ItemCapability.class);
                Class<?> actClass = Class.forName("mekanism.api.Action");
                Object exec = Enum.valueOf((Class<Enum>) actClass, "EXECUTE");

                strictEnergyItemCap = itemCap;
                getCapabilityMethod = getCap;
                actionClass = actClass;
                executeAction = exec;

                try {
                    Class<?> flClass = Class.forName("mekanism.api.math.FloatingLong");
                    floatingLongClass = flClass;
                    floatingLongCreateMethod = flClass.getMethod("create", double.class);
                    floatingLongDoubleValueMethod = flClass.getMethod("doubleValue");
                } catch (Throwable ignored) {
                    floatingLongClass = null;
                }
            } catch (Throwable ignored) {
                strictEnergyItemCap = null;
                getCapabilityMethod = null;
                actionClass = null;
                executeAction = null;
            } finally {
                bridgeResolved = true;
            }
        }
    }

    /**
     * Attempts to charge a Mekanism Joules-based item using Mekanism's {@code STRICT_ENERGY}
     * item capability (1 FE = 2.5 J).
     *
     * @param stack Target item stack
     * @param maxFe Maximum FE available to transfer
     * @return Actual FE consumed (0 if item does not accept Mekanism Joules or is full)
     */
    public static int chargeMekanismItem(ItemStack stack, int maxFe) {
        if (!isLoaded() || stack.isEmpty() || maxFe <= 0) {
            return 0;
        }
        ensureBridgeResolved();
        if (strictEnergyItemCap == null || getCapabilityMethod == null || actionClass == null || executeAction == null) {
            return 0;
        }
        try {
            Object handler = getCapabilityMethod.invoke(stack, strictEnergyItemCap);
            if (handler == null) {
                return 0;
            }

            long joulesToInsert = Math.max(1L, Math.round(maxFe * FE_TO_JOULES_RATIO));
            // Try Mekanism 10.6+ long-based insertEnergy(long, Action)
            try {
                Method insertLong = handler.getClass().getMethod("insertEnergy", long.class, actionClass);
                Object remObj = insertLong.invoke(handler, joulesToInsert, executeAction);
                if (remObj instanceof Number remNum) {
                    long acceptedJ = Math.max(0L, joulesToInsert - remNum.longValue());
                    if (acceptedJ > 0L) {
                        int consumedFe = (int) Math.ceil(acceptedJ / FE_TO_JOULES_RATIO);
                        return Math.min(maxFe, Math.max(1, consumedFe));
                    }
                }
            } catch (NoSuchMethodException ignored) {
                // Fallback for FloatingLong-based Mekanism API versions
                if (floatingLongClass != null && floatingLongCreateMethod != null && floatingLongDoubleValueMethod != null) {
                    Object flAmount = floatingLongCreateMethod.invoke(null, maxFe * FE_TO_JOULES_RATIO);
                    Method insertFl = handler.getClass().getMethod("insertEnergy", floatingLongClass, actionClass);
                    Object remObj = insertFl.invoke(handler, flAmount, executeAction);
                    if (remObj != null) {
                        double remVal = ((Number) floatingLongDoubleValueMethod.invoke(remObj)).doubleValue();
                        double acceptedJ = Math.max(0.0, (maxFe * FE_TO_JOULES_RATIO) - remVal);
                        if (acceptedJ > 1e-6) {
                            int consumedFe = (int) Math.ceil(acceptedJ / FE_TO_JOULES_RATIO);
                            return Math.min(maxFe, Math.max(1, consumedFe));
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }
}
