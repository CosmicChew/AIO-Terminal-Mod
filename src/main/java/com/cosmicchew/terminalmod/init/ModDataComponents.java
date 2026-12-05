package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TerminalMod.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_ENERGY =
            DATA_COMPONENTS.registerComponentType("stored_energy", builder ->
                    builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> STORED_ENERGY_LONG =
            DATA_COMPONENTS.registerComponentType("stored_energy_long", builder ->
                    builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.neoforged.neoforge.fluids.FluidStack>> STORED_FLUID =
            DATA_COMPONENTS.registerComponentType("stored_fluid", builder ->
                    builder.persistent(net.neoforged.neoforge.fluids.FluidStack.CODEC)
                            .networkSynchronized(net.neoforged.neoforge.fluids.FluidStack.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CANISTER_DAMAGE =
            DATA_COMPONENTS.registerComponentType("canister_damage", builder ->
                    builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> DRILL_AOE_MODE =
            DATA_COMPONENTS.registerComponentType("drill_aoe_mode", builder ->
                    builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.cosmicchew.terminalmod.item.SuitChargeModule>> SUIT_CHARGE_MODULE =
            DATA_COMPONENTS.registerComponentType("suit_charge_module", builder ->
                    builder.persistent(com.cosmicchew.terminalmod.item.SuitChargeModule.CODEC)
                            .networkSynchronized(com.cosmicchew.terminalmod.item.SuitChargeModule.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.cosmicchew.terminalmod.item.MekSuitUpgradeData>> MEK_SUIT_UPGRADES =
            DATA_COMPONENTS.registerComponentType("mek_suit_upgrades", builder ->
                    builder.persistent(com.cosmicchew.terminalmod.item.MekSuitUpgradeData.CODEC)
                            .networkSynchronized(com.cosmicchew.terminalmod.item.MekSuitUpgradeData.STREAM_CODEC)
            );
}
