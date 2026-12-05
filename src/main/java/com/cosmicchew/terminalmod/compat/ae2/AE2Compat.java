package com.cosmicchew.terminalmod.compat.ae2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;

public class AE2Compat {
    public static final String MODID = "ae2";
    public static final double AE_TO_FE_RATIO = 2.0; // Standard AE2 conversion: 1 AE = 2 FE

    public static double getConversionRatio() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getAe2ConversionRatio();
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
                // Look for extractAEPower or extractPower methods on AE2 block entities
                for (var method : neighborBe.getClass().getMethods()) {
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

    /**
     * Charges an Applied Energistics 2 power-storage item (implementing {@code IAEItemPowerStorage})
     * converting Forge Energy at 2 FE = 1 AE. Strictly guarded by {@code ModList.get().isLoaded("ae2")}.
     *
     * @param stack Target item stack
     * @param maxFe Maximum FE available to transfer
     * @return Actual FE consumed (0 if item is not an AE2 power storage item or is full)
     */
    public static int chargeAE2Item(net.minecraft.world.item.ItemStack stack, int maxFe) {
        if (!isLoaded() || stack.isEmpty() || maxFe < 2) {
            return 0;
        }
        try {
            net.minecraft.world.item.Item item = stack.getItem();
            if (!item.getClass().getName().startsWith("appeng.")) {
                // Still allow addon items implementing IAEItemPowerStorage
                Class<?> storageIface = Class.forName("appeng.api.implementations.items.IAEItemPowerStorage");
                if (!storageIface.isInstance(item)) {
                    return 0;
                }
            }
            Class<?> storageIface = Class.forName("appeng.api.implementations.items.IAEItemPowerStorage");
            if (!storageIface.isInstance(item)) {
                return 0;
            }
            Class<?> actionableClass = Class.forName("appeng.api.config.Actionable");
            Object modulate = Enum.valueOf(actionableClass.asSubclass(Enum.class), "MODULATE");
            var injectMethod = storageIface.getMethod("injectAEPower", net.minecraft.world.item.ItemStack.class, double.class, actionableClass);

            double maxAe = maxFe / AE_TO_FE_RATIO;
            Object rejectedObj = injectMethod.invoke(item, stack, maxAe, modulate);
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
