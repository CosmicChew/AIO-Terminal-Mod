package com.cosmicchew.terminalmod.compat.ae2;

import com.cosmicchew.terminalmod.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

public class AE2Compat {
    public static final String MODID = "ae2";
    public static final double AE_TO_FE_RATIO = 2.0; // Standard AE2 conversion: 1 AE = 2 FE

    private static volatile boolean itemBridgeResolved = false;
    @Nullable
    private static Class<?> storageIfaceClass;
    @Nullable
    private static Object actionableModulate;
    @Nullable
    private static Method injectPowerMethod;

    public static double getConversionRatio() {
        return ServerConfig.getAe2ConversionRatio();
    }

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MODID);
    }

    /**
     * Pulls AE grid energy from adjacent Applied Energistics 2 blocks (e.g. ME cables, Energy Acceptors, Energy Cells)
     * and converts it to Forge Energy (FE) at the configured conversion ratio.
     * Soft-checked so AE2 is never a hard runtime or compile dependency.
     *
     * @param level World level
     * @param pos Terminal block position
     * @param maxReceiveFE Maximum FE the terminal block can accept in this tick
     * @return Actual FE received and converted from AE2 power
     */
    public static int pullPowerFromAdjacentAE2(Level level, BlockPos pos, int maxReceiveFE) {
        if (!isLoaded() || level == null || pos == null || maxReceiveFE <= 0) {
            return 0;
        }

        double ratio = getConversionRatio();
        double neededAE = maxReceiveFE / ratio;
        int totalReceivedFE = 0;

        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = pos.relative(dir);
            BlockEntity neighborBe = level.getBlockEntity(neighborPos);
            if (neighborBe == null) continue;

            String className = neighborBe.getClass().getName();
            if (!className.startsWith("appeng.")) continue;

            try {
                for (Method method : neighborBe.getClass().getMethods()) {
                    if ((method.getName().equals("extractAEPower") || method.getName().equals("extractPower"))
                            && method.getParameterCount() >= 1) {
                        Class<?>[] params = method.getParameterTypes();
                        if (params[0] == double.class) {
                            Object[] args = new Object[params.length];
                            args[0] = neededAE;
                            for (int i = 1; i < params.length; i++) {
                                if (params[i].isEnum()) {
                                    Object[] constants = params[i].getEnumConstants();
                                    args[i] = (constants != null && constants.length > 0) ? constants[0] : null;
                                }
                            }
                            Object result = method.invoke(neighborBe, args);
                            if (result instanceof Number num) {
                                double extractedAE = num.doubleValue();
                                int fe = (int) (extractedAE * ratio);
                                if (fe > 0) {
                                    totalReceivedFE += fe;
                                    neededAE -= extractedAE;
                                    if (neededAE <= 0) break;
                                }
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
            }

            if (neededAE <= 0) break;
        }

        return totalReceivedFE;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void ensureItemBridgeResolved() {
        if (itemBridgeResolved) return;
        synchronized (AE2Compat.class) {
            if (itemBridgeResolved) return;
            try {
                Class<?> iface = Class.forName("appeng.api.implementations.items.IAEItemPowerStorage");
                Class<?> actionableClass = Class.forName("appeng.api.config.Actionable");
                Object modulate = Enum.valueOf((Class<Enum>) actionableClass, "MODULATE");
                Method inject = iface.getMethod("injectAEPower", ItemStack.class, double.class, actionableClass);

                storageIfaceClass = iface;
                actionableModulate = modulate;
                injectPowerMethod = inject;
            } catch (Throwable ignored) {
                storageIfaceClass = null;
                actionableModulate = null;
                injectPowerMethod = null;
            } finally {
                itemBridgeResolved = true;
            }
        }
    }

    /**
     * Charges an Applied Energistics 2 power-storage item (implementing {@code IAEItemPowerStorage})
     * converting Forge Energy at 2 FE = 1 AE. Strictly guarded by {@code ModList.get().isLoaded("ae2")}.
     *
     * @param stack Target item stack
     * @param maxFe Maximum FE available to transfer
     * @return Actual FE consumed (0 if item is not an AE2 power storage item or is full)
     */
    public static int chargeAE2Item(ItemStack stack, int maxFe) {
        if (!isLoaded() || stack.isEmpty() || maxFe < 2) {
            return 0;
        }
        ensureItemBridgeResolved();
        if (storageIfaceClass == null || actionableModulate == null || injectPowerMethod == null) {
            return 0;
        }
        try {
            Item item = stack.getItem();
            if (!storageIfaceClass.isInstance(item)) {
                return 0;
            }

            double maxAe = maxFe / AE_TO_FE_RATIO;
            Object rejectedObj = injectPowerMethod.invoke(item, stack, maxAe, actionableModulate);
            if (rejectedObj instanceof Number rejectedNum) {
                double acceptedAe = Math.max(0.0, maxAe - rejectedNum.doubleValue());
                if (acceptedAe > 1e-6) {
                    int consumedFe = (int) Math.ceil(acceptedAe * AE_TO_FE_RATIO);
                    return Math.min(maxFe, Math.max(1, consumedFe));
                }
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }
}
