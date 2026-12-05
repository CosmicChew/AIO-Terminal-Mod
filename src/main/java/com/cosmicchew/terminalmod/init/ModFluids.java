package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.material.FluidType;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.EnumMap;
import java.util.Map;

/**
 * Enum-driven registration for all industrial FluidTypes and BaseFlowingFluid source/flowing pairs.
 */
public class ModFluids {
    public static final DeferredRegister<net.neoforged.neoforge.fluids.FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, TerminalMod.MODID);

    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, TerminalMod.MODID);

    public static final Map<FluidType, DeferredHolder<net.neoforged.neoforge.fluids.FluidType, net.neoforged.neoforge.fluids.FluidType>> TYPES =
            new EnumMap<>(FluidType.class);

    public static final Map<FluidType, DeferredHolder<Fluid, BaseFlowingFluid.Source>> SOURCES =
            new EnumMap<>(FluidType.class);

    public static final Map<FluidType, DeferredHolder<Fluid, BaseFlowingFluid.Flowing>> FLOWING =
            new EnumMap<>(FluidType.class);

    static {
        for (FluidType type : FluidType.values()) {
            DeferredHolder<net.neoforged.neoforge.fluids.FluidType, net.neoforged.neoforge.fluids.FluidType> fluidTypeHolder =
                    FLUID_TYPES.register(type.getId(), () -> new net.neoforged.neoforge.fluids.FluidType(
                            net.neoforged.neoforge.fluids.FluidType.Properties.create()
                                    .descriptionId("fluid_type." + TerminalMod.MODID + "." + type.getId())
                                    .density(type.getDensity())
                                    .viscosity(type.getViscosity())
                                    .temperature(type.getTemperature())
                                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                    ));
            TYPES.put(type, fluidTypeHolder);

            BaseFlowingFluid.Properties properties = new BaseFlowingFluid.Properties(
                    fluidTypeHolder,
                    () -> SOURCES.get(type).get(),
                    () -> FLOWING.get(type).get()
            )
                    .slopeFindDistance(type.getSlopeFindDistance())
                    .levelDecreasePerBlock(type.getLevelDecreasePerBlock())
                    .tickRate(type.getTickRate())
                    .block(() -> ModBlocks.FLUID_BLOCKS.get(type).get())
                    .bucket(() -> ModItems.FLUID_BUCKETS.get(type).get());

            SOURCES.put(type, FLUIDS.register(type.getId(), () -> new BaseFlowingFluid.Source(properties)));
            FLOWING.put(type, FLUIDS.register(type.getFlowingId(), () -> new BaseFlowingFluid.Flowing(properties)));
        }
    }
}
